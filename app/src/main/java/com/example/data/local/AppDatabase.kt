package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.AutoRuleDao
import com.example.data.local.dao.BudgetDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.LoanDao
import com.example.data.local.dao.NotificationLogDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.dao.WalletDao
import com.example.data.local.entity.AutoRuleEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CategoryType
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.NotificationLogEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.WalletEntity
import com.example.data.local.entity.WalletType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        WalletEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        AutoRuleEntity::class,
        NotificationLogEntity::class,
        LoanEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun autoRuleDao(): AutoRuleDao
    abstract fun notificationLogDao(): NotificationLogDao
    abstract fun loanDao(): LoanDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `loans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `direction` TEXT NOT NULL,
                        `source_type` TEXT NOT NULL,
                        `counterparty_name` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `principal_amount` INTEGER NOT NULL,
                        `monthly_fee` INTEGER NOT NULL,
                        `total_installments` INTEGER NOT NULL,
                        `paid_installments` INTEGER NOT NULL,
                        `paid_amount` INTEGER NOT NULL,
                        `monthly_due_day` INTEGER NOT NULL,
                        `start_date` INTEGER NOT NULL,
                        `next_due_date` INTEGER NOT NULL,
                        `wallet_id` INTEGER,
                        `reminder_enabled` INTEGER NOT NULL,
                        `reminder_days_before` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `note` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loans_direction` ON `loans` (`direction`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loans_status` ON `loans` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_loans_next_due_date` ON `loans` (`next_due_date`)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): AppDatabase {
            return Room.databaseBuilder(
                context,
                AppDatabase::class.java,
                "so_thu_chi.db"
            )
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            INSTANCE?.let { populateDefaults(it) }
                        }
                    }
                })
                .build()
        }

        suspend fun populateDefaults(db: AppDatabase) {
            val walletDao = db.walletDao()
            val categoryDao = db.categoryDao()
            val autoRuleDao = db.autoRuleDao()

            if (walletDao.getAllWalletsOnce().isEmpty()) {
                walletDao.insertWallet(
                    WalletEntity(
                        name = "Tiền mặt",
                        type = WalletType.CASH.name,
                        balance = 0L,
                        initialBalance = 0L,
                        iconName = "payments",
                        colorHex = "#0F6B5E"
                    )
                )
            }

            if (categoryDao.getAllCategoriesOnce().isEmpty()) {
                val defaultCategories = listOf(
                    CategoryEntity(name = "Ăn uống", type = CategoryType.EXPENSE.name, iconName = "restaurant", colorHex = "#EA580C", sortOrder = 1),
                    CategoryEntity(name = "Di chuyển", type = CategoryType.EXPENSE.name, iconName = "directions_car", colorHex = "#0284C7", sortOrder = 2),
                    CategoryEntity(name = "Mua sắm", type = CategoryType.EXPENSE.name, iconName = "shopping_bag", colorHex = "#DB2777", sortOrder = 3),
                    CategoryEntity(name = "Hóa đơn", type = CategoryType.EXPENSE.name, iconName = "receipt_long", colorHex = "#7C3AED", sortOrder = 4),
                    CategoryEntity(name = "Giải trí", type = CategoryType.EXPENSE.name, iconName = "sports_esports", colorHex = "#0D9488", sortOrder = 5),
                    CategoryEntity(name = "Sức khỏe", type = CategoryType.EXPENSE.name, iconName = "medical_services", colorHex = "#DC2626", sortOrder = 6),
                    CategoryEntity(name = "Giáo dục", type = CategoryType.EXPENSE.name, iconName = "school", colorHex = "#2563EB", sortOrder = 7),
                    CategoryEntity(name = "Khác", type = CategoryType.EXPENSE.name, iconName = "category", colorHex = "#64748B", sortOrder = 8),
                    CategoryEntity(name = "Lương", type = CategoryType.INCOME.name, iconName = "account_balance_wallet", colorHex = "#15803D", sortOrder = 9),
                    CategoryEntity(name = "Thưởng", type = CategoryType.INCOME.name, iconName = "card_giftcard", colorHex = "#CA8A04", sortOrder = 10),
                    CategoryEntity(name = "Hoàn tiền", type = CategoryType.INCOME.name, iconName = "savings", colorHex = "#059669", sortOrder = 11),
                    CategoryEntity(name = "Thu nhập khác", type = CategoryType.INCOME.name, iconName = "attach_money", colorHex = "#0F766E", sortOrder = 12)
                )
                categoryDao.insertAll(defaultCategories)

                val insertedCategories = categoryDao.getAllCategoriesOnce()
                val foodId = insertedCategories.firstOrNull { it.name == "Ăn uống" }?.id
                val transportId = insertedCategories.firstOrNull { it.name == "Di chuyển" }?.id
                val shoppingId = insertedCategories.firstOrNull { it.name == "Mua sắm" }?.id
                val billId = insertedCategories.firstOrNull { it.name == "Hóa đơn" }?.id

                val starterRules = buildList {
                    if (transportId != null) {
                        add(AutoRuleEntity(keyword = "GRAB", categoryId = transportId, priority = 10))
                        add(AutoRuleEntity(keyword = "BE ", categoryId = transportId, priority = 9))
                        add(AutoRuleEntity(keyword = "XANH SM", categoryId = transportId, priority = 10))
                    }
                    if (foodId != null) {
                        add(AutoRuleEntity(keyword = "HIGHLANDS", categoryId = foodId, priority = 10))
                        add(AutoRuleEntity(keyword = "PHUC LONG", categoryId = foodId, priority = 10))
                        add(AutoRuleEntity(keyword = "SHOPEEFOOD", categoryId = foodId, priority = 11))
                    }
                    if (shoppingId != null) {
                        add(AutoRuleEntity(keyword = "SHOPEE", categoryId = shoppingId, priority = 8))
                        add(AutoRuleEntity(keyword = "WINMART", categoryId = shoppingId, priority = 9))
                        add(AutoRuleEntity(keyword = "CIRCLE K", categoryId = shoppingId, priority = 9))
                    }
                    if (billId != null) {
                        add(AutoRuleEntity(keyword = "EVN", categoryId = billId, priority = 10))
                        add(AutoRuleEntity(keyword = "TIEN DIEN", categoryId = billId, priority = 10))
                    }
                }
                if (starterRules.isNotEmpty()) {
                    autoRuleDao.insertAll(starterRules)
                }
            }
        }
    }
}

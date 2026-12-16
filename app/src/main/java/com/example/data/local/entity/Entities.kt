package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class WalletType(val labelVi: String) {
    CASH("Tiền mặt"),
    BANK("Ngân hàng"),
    E_WALLET("Ví điện tử"),
    CREDIT("Thẻ tín dụng")
}

enum class CategoryType(val labelVi: String) {
    EXPENSE("Chi tiêu"),
    INCOME("Thu nhập")
}

enum class TransactionType(val labelVi: String) {
    EXPENSE("Chi tiêu"),
    INCOME("Thu nhập"),
    TRANSFER("Chuyển ví")
}

enum class TransactionSource(val labelVi: String) {
    MANUAL("Nhập tay"),
    NOTIFICATION("Thông báo Bank"),
    AI_TEXT("AI Nhập nhanh"),
    AI_RECEIPT("AI Quét hóa đơn")
}

enum class TransactionStatus {
    CONFIRMED,
    PENDING_CATEGORY
}

enum class NotificationParseStatus {
    SUCCESS,
    AI_FALLBACK_SUCCESS,
    FAILED,
    IGNORED_DUPLICATE,
    IGNORED_NON_TRANSACTION
}

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String, // WalletType.name
    val balance: Long = 0L,
    @ColumnInfo(name = "initial_balance") val initialBalance: Long = 0L,
    @ColumnInfo(name = "linked_package_name") val linkedPackageName: String? = null,
    @ColumnInfo(name = "account_suffix") val accountSuffix: String? = null,
    @ColumnInfo(name = "icon_name") val iconName: String = "wallet",
    @ColumnInfo(name = "color_hex") val colorHex: String = "#0F6B5E",
    @ColumnInfo(name = "is_archived") val isArchived: Boolean = false
)

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val type: String, // CategoryType.name
    @ColumnInfo(name = "icon_name") val iconName: String,
    @ColumnInfo(name = "color_hex") val colorHex: String,
    @ColumnInfo(name = "sort_order") val sortOrder: Int = 0
)

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["wallet_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = WalletEntity::class,
            parentColumns = ["id"],
            childColumns = ["to_wallet_id"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["wallet_id"]),
        Index(value = ["to_wallet_id"]),
        Index(value = ["category_id"]),
        Index(value = ["transaction_date"]),
        Index(value = ["raw_notification_hash"])
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val amount: Long,
    val type: String, // TransactionType.name
    @ColumnInfo(name = "wallet_id") val walletId: Long,
    @ColumnInfo(name = "to_wallet_id") val toWalletId: Long? = null,
    @ColumnInfo(name = "category_id") val categoryId: Long? = null,
    val note: String = "",
    @ColumnInfo(name = "transaction_date") val transactionDate: Long,
    val source: String = TransactionSource.MANUAL.name,
    @ColumnInfo(name = "raw_notification_hash") val rawNotificationHash: String? = null,
    val status: String = TransactionStatus.CONFIRMED.name,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "budgets",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["category_id"]), Index(value = ["month_year"])]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "category_id") val categoryId: Long? = null, // null = total monthly budget
    @ColumnInfo(name = "amount_limit") val amountLimit: Long,
    @ColumnInfo(name = "month_year") val monthYear: String, // "YYYY-MM"
    @ColumnInfo(name = "alert_percent") val alertPercent: Int = 80
)

@Entity(
    tableName = "auto_rules",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["category_id"])]
)
data class AutoRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val keyword: String,
    @ColumnInfo(name = "category_id") val categoryId: Long,
    val priority: Int = 0
)

@Entity(tableName = "notification_logs")
data class NotificationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    @ColumnInfo(name = "package_name") val packageName: String,
    val title: String? = null,
    val content: String,
    @ColumnInfo(name = "received_at") val receivedAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "parse_status") val parseStatus: String,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null
)

data class TransactionWithDetails(
    @Embedded val transaction: TransactionEntity,
    @Relation(
        parentColumn = "wallet_id",
        entityColumn = "id"
    )
    val wallet: WalletEntity?,
    @Relation(
        parentColumn = "to_wallet_id",
        entityColumn = "id"
    )
    val toWallet: WalletEntity?,
    @Relation(
        parentColumn = "category_id",
        entityColumn = "id"
    )
    val category: CategoryEntity?
)

enum class LoanDirection(val labelVi: String) {
    BORROW("Đi vay / Trả góp"),
    LEND("Cho vay")
}

enum class LoanSourceType(val labelVi: String) {
    PERSON("Người quen"),
    BANK("Ngân hàng"),
    QUICK_LOAN_WALLET("Ví vay nhanh")
}

enum class LoanStatus(val labelVi: String) {
    ACTIVE("Đang theo dõi"),
    COMPLETED("Đã tất toán")
}

@Entity(
    tableName = "loans",
    indices = [
        Index(value = ["direction"]),
        Index(value = ["status"]),
        Index(value = ["next_due_date"])
    ]
)
data class LoanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val direction: String = LoanDirection.BORROW.name, // BORROW | LEND
    @ColumnInfo(name = "source_type") val sourceType: String = LoanSourceType.PERSON.name, // PERSON | BANK | QUICK_LOAN_WALLET
    @ColumnInfo(name = "counterparty_name") val counterpartyName: String,
    val title: String,
    @ColumnInfo(name = "principal_amount") val principalAmount: Long,
    @ColumnInfo(name = "monthly_fee") val monthlyFee: Long = 0L,
    @ColumnInfo(name = "total_installments") val totalInstallments: Int = 1,
    @ColumnInfo(name = "paid_installments") val paidInstallments: Int = 0,
    @ColumnInfo(name = "paid_amount") val paidAmount: Long = 0L,
    @ColumnInfo(name = "monthly_due_day") val monthlyDueDay: Int = 1,
    @ColumnInfo(name = "start_date") val startDateMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "next_due_date") val nextDueDateMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "wallet_id") val walletId: Long? = null,
    @ColumnInfo(name = "reminder_enabled") val reminderEnabled: Boolean = true,
    @ColumnInfo(name = "reminder_days_before") val reminderDaysBefore: Int = 3,
    val status: String = LoanStatus.ACTIVE.name,
    val note: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)

fun LoanEntity.totalMonthlyFeeAmount(): Long {
    val months = totalInstallments.coerceAtLeast(1)
    return monthlyFee.coerceAtLeast(0L) * months
}

fun LoanEntity.totalPayableAmount(): Long {
    return (principalAmount.coerceAtLeast(0L) + totalMonthlyFeeAmount()).coerceAtLeast(0L)
}

fun LoanEntity.remainingAmount(): Long {
    return (totalPayableAmount() - paidAmount.coerceAtLeast(0L)).coerceAtLeast(0L)
}

fun LoanEntity.monthlyInstallmentAmount(): Long {
    if (status == LoanStatus.COMPLETED.name) return 0L
    val rem = remainingAmount()
    if (rem <= 0L) return 0L
    val months = totalInstallments.coerceAtLeast(1)
    val baseMonthlyPrincipal = principalAmount.coerceAtLeast(0L) / months
    val plannedMonthly = (baseMonthlyPrincipal + monthlyFee.coerceAtLeast(0L)).coerceAtLeast(1L)
    return minOf(plannedMonthly, rem)
}


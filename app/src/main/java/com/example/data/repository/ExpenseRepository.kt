package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AutoRuleEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.LoanDirection
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.LoanStatus
import com.example.data.local.entity.NotificationLogEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionSource
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.TransactionWithDetails
import com.example.data.local.entity.WalletEntity
import com.example.data.local.entity.totalPayableAmount
import com.example.util.Formatters
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject

class ExpenseRepository(private val db: AppDatabase) {
    private val walletDao = db.walletDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val autoRuleDao = db.autoRuleDao()
    private val notificationLogDao = db.notificationLogDao()
    private val loanDao = db.loanDao()

    val activeWallets: Flow<List<WalletEntity>> = walletDao.observeActiveWallets()
    val allWallets: Flow<List<WalletEntity>> = walletDao.observeAllWallets()
    val categories: Flow<List<CategoryEntity>> = categoryDao.observeCategories()
    val transactionsWithDetails: Flow<List<TransactionWithDetails>> = transactionDao.observeAllTransactionsWithDetails()
    val pendingTransactions: Flow<List<TransactionWithDetails>> = transactionDao.observePendingTransactions()
    val autoRules: Flow<List<AutoRuleEntity>> = autoRuleDao.observeRules()
    val notificationLogs: Flow<List<NotificationLogEntity>> = notificationLogDao.observeRecentLogs()
    val loans: Flow<List<LoanEntity>> = loanDao.observeAllLoans()

    fun observeBudgets(monthYear: String): Flow<List<BudgetEntity>> = budgetDao.observeBudgetsForMonth(monthYear)

    suspend fun insertTransaction(tx: TransactionEntity): Long {
        require(tx.amount > 0L) { "Số tiền phải lớn hơn 0" }
        return db.withTransaction {
            val id = transactionDao.insertRaw(tx)
            applyBalanceEffect(tx, reverse = false)
            id
        }
    }

    suspend fun updateTransaction(newTx: TransactionEntity) {
        require(newTx.amount > 0L) { "Số tiền phải lớn hơn 0" }
        db.withTransaction {
            val oldTx = transactionDao.getById(newTx.id)
            if (oldTx != null) {
                applyBalanceEffect(oldTx, reverse = true)
            }
            transactionDao.updateRaw(newTx)
            applyBalanceEffect(newTx, reverse = false)
        }
    }

    suspend fun deleteTransaction(txId: Long): TransactionEntity? {
        return db.withTransaction {
            val existing = transactionDao.getById(txId) ?: return@withTransaction null
            applyBalanceEffect(existing, reverse = true)
            transactionDao.deleteRawById(txId)
            existing
        }
    }

    suspend fun assignCategoryAndConfirm(transactionId: Long, categoryId: Long) {
        transactionDao.assignCategoryAndConfirm(transactionId, categoryId)
    }

    private suspend fun applyBalanceEffect(tx: TransactionEntity, reverse: Boolean) {
        val factor = if (reverse) -1L else 1L
        when (tx.type) {
            TransactionType.EXPENSE.name -> {
                walletDao.adjustBalance(tx.walletId, -tx.amount * factor)
            }
            TransactionType.INCOME.name -> {
                walletDao.adjustBalance(tx.walletId, tx.amount * factor)
            }
            TransactionType.TRANSFER.name -> {
                walletDao.adjustBalance(tx.walletId, -tx.amount * factor)
                tx.toWalletId?.let { targetId ->
                    walletDao.adjustBalance(targetId, tx.amount * factor)
                }
            }
        }
    }

    suspend fun saveWallet(wallet: WalletEntity): Long {
        return if (wallet.id == 0L) {
            walletDao.insertWallet(wallet)
        } else {
            walletDao.updateWallet(wallet)
            wallet.id
        }
    }

    suspend fun archiveOrDeleteWallet(wallet: WalletEntity) {
        walletDao.updateWallet(wallet.copy(isArchived = true))
    }

    suspend fun saveCategory(category: CategoryEntity): Long = categoryDao.insertCategory(category)

    suspend fun saveBudget(budget: BudgetEntity): Long = budgetDao.insertBudget(budget)

    suspend fun deleteBudget(id: Long) = budgetDao.deleteBudgetById(id)

    suspend fun saveAutoRule(rule: AutoRuleEntity): Long = autoRuleDao.insertRule(rule)

    suspend fun deleteAutoRule(id: Long) = autoRuleDao.deleteRuleById(id)

    suspend fun saveLoan(
        loan: LoanEntity,
        createInitialWalletTx: Boolean
    ): Pair<LoanEntity, TransactionEntity?> {
        require(loan.principalAmount > 0L) { "Số tiền gốc phải lớn hơn 0" }
        require(loan.counterpartyName.isNotBlank()) { "Tên đối tác không được để trống" }
        require(loan.title.isNotBlank()) { "Tên khoản vay không được để trống" }

        return db.withTransaction {
            val savedLoan: LoanEntity
            var createdTx: TransactionEntity? = null

            if (loan.id == 0L) {
                val newId = loanDao.insertLoan(loan)
                savedLoan = loan.copy(id = newId)
                if (createInitialWalletTx && loan.walletId != null) {
                    val txType = if (loan.direction == LoanDirection.BORROW.name) {
                        TransactionType.INCOME
                    } else {
                        TransactionType.EXPENSE
                    }
                    val notePrefix = if (loan.direction == LoanDirection.BORROW.name) {
                        "Nhận tiền vay"
                    } else {
                        "Giải ngân cho vay"
                    }
                    val rawTx = TransactionEntity(
                        amount = loan.principalAmount,
                        type = txType.name,
                        walletId = loan.walletId,
                        categoryId = null,
                        note = "$notePrefix: ${loan.title} (${loan.counterpartyName})",
                        transactionDate = loan.startDateMillis,
                        source = TransactionSource.MANUAL.name,
                        status = TransactionStatus.CONFIRMED.name
                    )
                    val txId = transactionDao.insertRaw(rawTx)
                    createdTx = rawTx.copy(id = txId)
                    applyBalanceEffect(createdTx, reverse = false)
                }
            } else {
                loanDao.updateLoan(loan)
                savedLoan = loan
            }
            savedLoan to createdTx
        }
    }

    suspend fun recordLoanPayment(
        loanId: Long,
        paymentAmount: Long,
        markInstallmentPaid: Boolean,
        walletId: Long?,
        createWalletTx: Boolean
    ): Pair<LoanEntity, TransactionEntity?>? {
        require(paymentAmount > 0L) { "Số tiền thanh toán phải lớn hơn 0" }
        return db.withTransaction {
            val existing = loanDao.getLoanById(loanId) ?: return@withTransaction null
            val totalPayable = existing.totalPayableAmount()
            val newPaidAmount = (existing.paidAmount + paymentAmount).coerceAtMost(totalPayable)
            val newPaidInstallments = if (markInstallmentPaid) {
                (existing.paidInstallments + 1).coerceAtMost(existing.totalInstallments.coerceAtLeast(1))
            } else {
                existing.paidInstallments
            }
            val isCompleted = newPaidAmount >= totalPayable ||
                (existing.totalInstallments > 1 && newPaidInstallments >= existing.totalInstallments)
            val nextStatus = if (isCompleted) LoanStatus.COMPLETED.name else LoanStatus.ACTIVE.name
            val nextDue = if (isCompleted) {
                existing.nextDueDateMillis
            } else {
                Formatters.advanceMonthKeepingDay(existing.nextDueDateMillis, existing.monthlyDueDay)
            }

            val updatedLoan = existing.copy(
                paidAmount = newPaidAmount,
                paidInstallments = newPaidInstallments,
                nextDueDateMillis = nextDue,
                status = nextStatus
            )
            loanDao.updateLoan(updatedLoan)

            var createdTx: TransactionEntity? = null
            if (createWalletTx && walletId != null) {
                val txType = if (existing.direction == LoanDirection.BORROW.name) {
                    TransactionType.EXPENSE
                } else {
                    TransactionType.INCOME
                }
                val actionLabel = if (existing.direction == LoanDirection.BORROW.name) {
                    "Trả góp/Trả nợ"
                } else {
                    "Thu nợ"
                }
                val periodText = if (existing.totalInstallments > 1) {
                    " kỳ $newPaidInstallments/${existing.totalInstallments}"
                } else ""
                val rawTx = TransactionEntity(
                    amount = paymentAmount,
                    type = txType.name,
                    walletId = walletId,
                    categoryId = null,
                    note = "$actionLabel$periodText: ${existing.title} (${existing.counterpartyName})",
                    transactionDate = System.currentTimeMillis(),
                    source = TransactionSource.MANUAL.name,
                    status = TransactionStatus.CONFIRMED.name
                )
                val txId = transactionDao.insertRaw(rawTx)
                createdTx = rawTx.copy(id = txId)
                applyBalanceEffect(createdTx, reverse = false)
            }

            updatedLoan to createdTx
        }
    }

    suspend fun toggleLoanReminder(loanId: Long, enabled: Boolean): LoanEntity? {
        return db.withTransaction {
            val existing = loanDao.getLoanById(loanId) ?: return@withTransaction null
            val updated = existing.copy(reminderEnabled = enabled)
            loanDao.updateLoan(updated)
            updated
        }
    }

    suspend fun deleteLoan(loanId: Long) {
        loanDao.deleteLoanById(loanId)
    }

    suspend fun clearNotificationLogs() = notificationLogDao.clearAll()

    suspend fun insertNotificationLog(log: NotificationLogEntity): Long = notificationLogDao.insertLog(log)

    suspend fun isDuplicateNotificationHash(hash: String): Boolean {
        return transactionDao.countByNotificationHash(hash) > 0
    }

    suspend fun findWalletsByPackage(packageName: String): List<WalletEntity> {
        return walletDao.findWalletsByPackage(packageName)
    }

    suspend fun getAllActiveWalletsOnce(): List<WalletEntity> = walletDao.getActiveWalletsOnce()

    suspend fun getAllCategoriesOnce(): List<CategoryEntity> = categoryDao.getAllCategoriesOnce()

    suspend fun matchAutoRuleCategoryId(note: String): Long? {
        if (note.isBlank()) return null
        val upperNote = note.uppercase()
        val rules = autoRuleDao.getAllRulesOnce()
        return rules.firstOrNull { rule ->
            rule.keyword.isNotBlank() && upperNote.contains(rule.keyword.trim().uppercase())
        }?.categoryId
    }

    /**
     * Checks if there was an opposite transaction of the same amount on a different wallet within 90 seconds.
     * If so, merges the existing transaction into a TRANSFER and returns true (caller skips inserting duplicate).
     */
    suspend fun tryMergeInternalTransfer(
        incomingType: TransactionType,
        amount: Long,
        incomingWalletId: Long,
        timestampMillis: Long,
        note: String,
        hash: String?
    ): Boolean {
        if (incomingType == TransactionType.TRANSFER) return false
        val oppositeType = if (incomingType == TransactionType.INCOME) {
            TransactionType.EXPENSE.name
        } else {
            TransactionType.INCOME.name
        }
        val windowStart = timestampMillis - 90_000L
        val windowEnd = timestampMillis + 90_000L

        return db.withTransaction {
            val pair = transactionDao.findPotentialTransferPair(
                type = oppositeType,
                amount = amount,
                excludeWalletId = incomingWalletId,
                startTime = windowStart,
                endTime = windowEnd
            ) ?: return@withTransaction false

            // Revert old balance effect on pair
            applyBalanceEffect(pair, reverse = true)

            val sourceWalletId = if (incomingType == TransactionType.INCOME) pair.walletId else incomingWalletId
            val targetWalletId = if (incomingType == TransactionType.INCOME) incomingWalletId else pair.walletId

            val merged = pair.copy(
                type = TransactionType.TRANSFER.name,
                walletId = sourceWalletId,
                toWalletId = targetWalletId,
                categoryId = null,
                status = TransactionStatus.CONFIRMED.name,
                note = if (pair.note.isBlank()) note else "${pair.note} ↔ Chuyển ví",
                rawNotificationHash = hash ?: pair.rawNotificationHash
            )
            transactionDao.updateRaw(merged)
            applyBalanceEffect(merged, reverse = false)
            true
        }
    }

    suspend fun exportToJson(): String {
        val wallets = walletDao.getAllWalletsOnce()
        val categories = categoryDao.getAllCategoriesOnce()
        val transactions = transactionDao.getAllTransactionsOnce()
        val budgets = budgetDao.getAllBudgetsOnce()
        val rules = autoRuleDao.getAllRulesOnce()
        val loansList = loanDao.getAllLoansOnce()

        val root = JSONObject().apply {
            put("app", "SoThuChi")
            put("schemaVersion", 2)
            put("exportedAt", System.currentTimeMillis())

            put("wallets", JSONArray().apply {
                wallets.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.id)
                        put("name", w.name)
                        put("type", w.type)
                        put("balance", w.balance)
                        put("initialBalance", w.initialBalance)
                        put("linkedPackageName", w.linkedPackageName ?: JSONObject.NULL)
                        put("accountSuffix", w.accountSuffix ?: JSONObject.NULL)
                        put("iconName", w.iconName)
                        put("colorHex", w.colorHex)
                        put("isArchived", w.isArchived)
                    })
                }
            })

            put("categories", JSONArray().apply {
                categories.forEach { c ->
                    put(JSONObject().apply {
                        put("id", c.id)
                        put("name", c.name)
                        put("type", c.type)
                        put("iconName", c.iconName)
                        put("colorHex", c.colorHex)
                        put("sortOrder", c.sortOrder)
                    })
                }
            })

            put("transactions", JSONArray().apply {
                transactions.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("amount", t.amount)
                        put("type", t.type)
                        put("walletId", t.walletId)
                        put("toWalletId", t.toWalletId ?: JSONObject.NULL)
                        put("categoryId", t.categoryId ?: JSONObject.NULL)
                        put("note", t.note)
                        put("transactionDate", t.transactionDate)
                        put("source", t.source)
                        put("rawNotificationHash", t.rawNotificationHash ?: JSONObject.NULL)
                        put("status", t.status)
                        put("createdAt", t.createdAt)
                    })
                }
            })

            put("budgets", JSONArray().apply {
                budgets.forEach { b ->
                    put(JSONObject().apply {
                        put("id", b.id)
                        put("categoryId", b.categoryId ?: JSONObject.NULL)
                        put("amountLimit", b.amountLimit)
                        put("monthYear", b.monthYear)
                        put("alertPercent", b.alertPercent)
                    })
                }
            })

            put("autoRules", JSONArray().apply {
                rules.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("keyword", r.keyword)
                        put("categoryId", r.categoryId)
                        put("priority", r.priority)
                    })
                }
            })

            put("loans", JSONArray().apply {
                loansList.forEach { l ->
                    put(JSONObject().apply {
                        put("id", l.id)
                        put("direction", l.direction)
                        put("sourceType", l.sourceType)
                        put("counterpartyName", l.counterpartyName)
                        put("title", l.title)
                        put("principalAmount", l.principalAmount)
                        put("monthlyFee", l.monthlyFee)
                        put("totalInstallments", l.totalInstallments)
                        put("paidInstallments", l.paidInstallments)
                        put("paidAmount", l.paidAmount)
                        put("monthlyDueDay", l.monthlyDueDay)
                        put("startDateMillis", l.startDateMillis)
                        put("nextDueDateMillis", l.nextDueDateMillis)
                        put("walletId", l.walletId ?: JSONObject.NULL)
                        put("reminderEnabled", l.reminderEnabled)
                        put("reminderDaysBefore", l.reminderDaysBefore)
                        put("status", l.status)
                        put("note", l.note)
                        put("createdAt", l.createdAt)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun importFromJson(jsonString: String) {
        val root = JSONObject(jsonString)
        if (root.optString("app") != "SoThuChi") {
            throw IllegalArgumentException("File sao lưu không đúng định dạng Sổ Thu Chi.")
        }

        val wallets = mutableListOf<WalletEntity>()
        val wArr = root.getJSONArray("wallets")
        for (i in 0 until wArr.length()) {
            val o = wArr.getJSONObject(i)
            wallets.add(
                WalletEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    type = o.getString("type"),
                    balance = o.getLong("balance"),
                    initialBalance = o.optLong("initialBalance", 0L),
                    linkedPackageName = o.optString("linkedPackageName").takeIf { !o.isNull("linkedPackageName") && it.isNotBlank() },
                    accountSuffix = o.optString("accountSuffix").takeIf { !o.isNull("accountSuffix") && it.isNotBlank() },
                    iconName = o.optString("iconName", "wallet"),
                    colorHex = o.optString("colorHex", "#0F6B5E"),
                    isArchived = o.optBoolean("isArchived", false)
                )
            )
        }

        val categories = mutableListOf<CategoryEntity>()
        val cArr = root.getJSONArray("categories")
        for (i in 0 until cArr.length()) {
            val o = cArr.getJSONObject(i)
            categories.add(
                CategoryEntity(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    type = o.getString("type"),
                    iconName = o.optString("iconName", "category"),
                    colorHex = o.optString("colorHex", "#64748B"),
                    sortOrder = o.optInt("sortOrder", i)
                )
            )
        }

        val transactions = mutableListOf<TransactionEntity>()
        val tArr = root.getJSONArray("transactions")
        for (i in 0 until tArr.length()) {
            val o = tArr.getJSONObject(i)
            transactions.add(
                TransactionEntity(
                    id = o.getLong("id"),
                    amount = o.getLong("amount"),
                    type = o.getString("type"),
                    walletId = o.getLong("walletId"),
                    toWalletId = if (o.isNull("toWalletId")) null else o.getLong("toWalletId"),
                    categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                    note = o.optString("note", ""),
                    transactionDate = o.getLong("transactionDate"),
                    source = o.optString("source", "MANUAL"),
                    rawNotificationHash = if (o.isNull("rawNotificationHash")) null else o.optString("rawNotificationHash"),
                    status = o.optString("status", TransactionStatus.CONFIRMED.name),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }

        val budgets = mutableListOf<BudgetEntity>()
        val bArr = root.optJSONArray("budgets") ?: JSONArray()
        for (i in 0 until bArr.length()) {
            val o = bArr.getJSONObject(i)
            budgets.add(
                BudgetEntity(
                    id = o.getLong("id"),
                    categoryId = if (o.isNull("categoryId")) null else o.getLong("categoryId"),
                    amountLimit = o.getLong("amountLimit"),
                    monthYear = o.getString("monthYear"),
                    alertPercent = o.optInt("alertPercent", 80)
                )
            )
        }

        val rules = mutableListOf<AutoRuleEntity>()
        val rArr = root.optJSONArray("autoRules") ?: JSONArray()
        for (i in 0 until rArr.length()) {
            val o = rArr.getJSONObject(i)
            rules.add(
                AutoRuleEntity(
                    id = o.getLong("id"),
                    keyword = o.getString("keyword"),
                    categoryId = o.getLong("categoryId"),
                    priority = o.optInt("priority", 0)
                )
            )
        }

        val loans = mutableListOf<LoanEntity>()
        val lArr = root.optJSONArray("loans") ?: JSONArray()
        for (i in 0 until lArr.length()) {
            val o = lArr.getJSONObject(i)
            loans.add(
                LoanEntity(
                    id = o.getLong("id"),
                    direction = o.optString("direction", LoanDirection.BORROW.name),
                    sourceType = o.optString("sourceType", "PERSON"),
                    counterpartyName = o.getString("counterpartyName"),
                    title = o.getString("title"),
                    principalAmount = o.getLong("principalAmount"),
                    monthlyFee = o.optLong("monthlyFee", 0L),
                    totalInstallments = o.optInt("totalInstallments", 1),
                    paidInstallments = o.optInt("paidInstallments", 0),
                    paidAmount = o.optLong("paidAmount", 0L),
                    monthlyDueDay = o.optInt("monthlyDueDay", 1),
                    startDateMillis = o.optLong("startDateMillis", System.currentTimeMillis()),
                    nextDueDateMillis = o.optLong("nextDueDateMillis", System.currentTimeMillis()),
                    walletId = if (o.isNull("walletId")) null else o.getLong("walletId"),
                    reminderEnabled = o.optBoolean("reminderEnabled", true),
                    reminderDaysBefore = o.optInt("reminderDaysBefore", 3),
                    status = o.optString("status", LoanStatus.ACTIVE.name),
                    note = o.optString("note", ""),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }

        db.withTransaction {
            transactionDao.deleteAll()
            budgetDao.deleteAll()
            autoRuleDao.deleteAll()
            loanDao.deleteAll()
            categoryDao.deleteAll()
            walletDao.deleteAll()

            if (wallets.isNotEmpty()) walletDao.insertAll(wallets)
            if (categories.isNotEmpty()) categoryDao.insertAll(categories)
            if (transactions.isNotEmpty()) transactionDao.insertAll(transactions)
            if (budgets.isNotEmpty()) budgetDao.insertAll(budgets)
            if (rules.isNotEmpty()) autoRuleDao.insertAll(rules)
            if (loans.isNotEmpty()) loanDao.insertAll(loans)
        }
    }
}

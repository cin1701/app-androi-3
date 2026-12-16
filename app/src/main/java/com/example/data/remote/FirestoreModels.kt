package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.entity.AutoRuleEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.WalletEntity
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class RemoteWallet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val name: String = "",
    val type: String = "CASH",
    val balance: Long = 0L,
    val initialBalance: Long = 0L,
    val linkedPackageName: String? = null,
    val accountSuffix: String? = null,
    val iconName: String = "wallet",
    val colorHex: String = "#0F6B5E",
    val archived: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): WalletEntity = WalletEntity(
        id = localId,
        name = name,
        type = type,
        balance = balance,
        initialBalance = initialBalance,
        linkedPackageName = linkedPackageName,
        accountSuffix = accountSuffix,
        iconName = iconName,
        colorHex = colorHex,
        isArchived = archived
    )
}

@Keep
@IgnoreExtraProperties
data class RemoteCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val name: String = "",
    val type: String = "EXPENSE",
    val iconName: String = "category",
    val colorHex: String = "#64748B",
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): CategoryEntity = CategoryEntity(
        id = localId,
        name = name,
        type = type,
        iconName = iconName,
        colorHex = colorHex,
        sortOrder = sortOrder
    )
}

@Keep
@IgnoreExtraProperties
data class RemoteTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val amount: Long = 0L,
    val type: String = "EXPENSE",
    val walletLocalId: Long = 0L,
    val toWalletLocalId: Long? = null,
    val categoryLocalId: Long? = null,
    val note: String = "",
    val transactionDate: Long = 0L,
    val source: String = "MANUAL",
    val rawNotificationHash: String? = null,
    val status: String = "CONFIRMED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): TransactionEntity = TransactionEntity(
        id = localId,
        amount = amount,
        type = type,
        walletId = walletLocalId,
        toWalletId = toWalletLocalId,
        categoryId = categoryLocalId,
        note = note,
        transactionDate = transactionDate,
        source = source,
        rawNotificationHash = rawNotificationHash,
        status = status
    )
}

@Keep
@IgnoreExtraProperties
data class RemoteBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val categoryLocalId: Long? = null,
    val amountLimit: Long = 0L,
    val monthYear: String = "",
    val alertPercent: Int = 80,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): BudgetEntity = BudgetEntity(
        id = localId,
        categoryId = categoryLocalId,
        amountLimit = amountLimit,
        monthYear = monthYear,
        alertPercent = alertPercent
    )
}

@Keep
@IgnoreExtraProperties
data class RemoteAutoRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val keyword: String = "",
    val categoryLocalId: Long = 0L,
    val priority: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): AutoRuleEntity = AutoRuleEntity(
        id = localId,
        keyword = keyword,
        categoryId = categoryLocalId,
        priority = priority
    )
}

@Keep
@IgnoreExtraProperties
data class RemoteLoan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val direction: String = "BORROW",
    val sourceType: String = "PERSON",
    val counterpartyName: String = "",
    val title: String = "",
    val principalAmount: Long = 0L,
    val monthlyFee: Long = 0L,
    val totalInstallments: Int = 1,
    val paidInstallments: Int = 0,
    val paidAmount: Long = 0L,
    val monthlyDueDay: Int = 1,
    val startDateMillis: Long = 0L,
    val nextDueDateMillis: Long = 0L,
    val walletLocalId: Long? = null,
    val reminderEnabled: Boolean = true,
    val reminderDaysBefore: Int = 3,
    val status: String = "ACTIVE",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toEntity(): LoanEntity = LoanEntity(
        id = localId,
        direction = direction,
        sourceType = sourceType,
        counterpartyName = counterpartyName,
        title = title,
        principalAmount = principalAmount,
        monthlyFee = monthlyFee,
        totalInstallments = totalInstallments,
        paidInstallments = paidInstallments,
        paidAmount = paidAmount,
        monthlyDueDay = monthlyDueDay,
        startDateMillis = startDateMillis,
        nextDueDateMillis = nextDueDateMillis,
        walletId = walletLocalId,
        reminderEnabled = reminderEnabled,
        reminderDaysBefore = reminderDaysBefore,
        status = status,
        note = note,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Suppress("UNCHECKED_CAST")
internal fun WalletEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "name" to name.take(80),
    "type" to type,
    "balance" to balance,
    "initialBalance" to initialBalance,
    "linkedPackageName" to linkedPackageName?.take(120),
    "accountSuffix" to accountSuffix?.take(10),
    "iconName" to iconName.take(40).ifBlank { "wallet" },
    "colorHex" to colorHex.take(16).ifBlank { "#0F6B5E" },
    "archived" to isArchived,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>

@Suppress("UNCHECKED_CAST")
internal fun WalletEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "name" to name.take(80),
    "type" to type,
    "balance" to balance,
    "initialBalance" to initialBalance,
    "linkedPackageName" to linkedPackageName?.take(120),
    "accountSuffix" to accountSuffix?.take(10),
    "iconName" to iconName.take(40).ifBlank { "wallet" },
    "colorHex" to colorHex.take(16).ifBlank { "#0F6B5E" },
    "archived" to isArchived,
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>

internal fun CategoryEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "name" to name.take(80),
    "type" to type,
    "iconName" to iconName.take(40).ifBlank { "category" },
    "colorHex" to colorHex.take(16).ifBlank { "#64748B" },
    "sortOrder" to sortOrder.coerceAtLeast(0),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun CategoryEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "name" to name.take(80),
    "type" to type,
    "iconName" to iconName.take(40).ifBlank { "category" },
    "colorHex" to colorHex.take(16).ifBlank { "#64748B" },
    "sortOrder" to sortOrder.coerceAtLeast(0),
    "updatedAt" to FieldValue.serverTimestamp()
)

@Suppress("UNCHECKED_CAST")
internal fun TransactionEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "amount" to amount,
    "type" to type,
    "walletLocalId" to walletId,
    "toWalletLocalId" to toWalletId,
    "categoryLocalId" to categoryId,
    "note" to note.take(500),
    "transactionDate" to transactionDate,
    "source" to source,
    "rawNotificationHash" to rawNotificationHash?.take(128),
    "status" to status,
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>

@Suppress("UNCHECKED_CAST")
internal fun TransactionEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "amount" to amount,
    "type" to type,
    "walletLocalId" to walletId,
    "toWalletLocalId" to toWalletId,
    "categoryLocalId" to categoryId,
    "note" to note.take(500),
    "transactionDate" to transactionDate,
    "source" to source,
    "rawNotificationHash" to rawNotificationHash?.take(128),
    "status" to status,
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>

@Suppress("UNCHECKED_CAST")
internal fun BudgetEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "categoryLocalId" to categoryId,
    "amountLimit" to amountLimit,
    "monthYear" to monthYear,
    "alertPercent" to alertPercent.coerceIn(1, 100),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>

@Suppress("UNCHECKED_CAST")
internal fun BudgetEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "categoryLocalId" to categoryId,
    "amountLimit" to amountLimit,
    "monthYear" to monthYear,
    "alertPercent" to alertPercent.coerceIn(1, 100),
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>

internal fun AutoRuleEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "keyword" to keyword.take(80),
    "categoryLocalId" to categoryId,
    "priority" to priority.coerceAtLeast(0),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)

internal fun AutoRuleEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "keyword" to keyword.take(80),
    "categoryLocalId" to categoryId,
    "priority" to priority.coerceAtLeast(0),
    "updatedAt" to FieldValue.serverTimestamp()
)

@Suppress("UNCHECKED_CAST")
internal fun LoanEntity.toFirestoreCreateMap(userId: String): Map<String, Any> = mapOf(
    "userId" to userId,
    "localId" to id,
    "direction" to direction,
    "sourceType" to sourceType,
    "counterpartyName" to counterpartyName.take(100),
    "title" to title.take(120),
    "principalAmount" to principalAmount.coerceAtLeast(1L),
    "monthlyFee" to monthlyFee.coerceAtLeast(0L),
    "totalInstallments" to totalInstallments.coerceIn(1, 600),
    "paidInstallments" to paidInstallments.coerceIn(0, 600),
    "paidAmount" to paidAmount.coerceAtLeast(0L),
    "monthlyDueDay" to monthlyDueDay.coerceIn(1, 31),
    "startDateMillis" to startDateMillis.coerceAtLeast(0L),
    "nextDueDateMillis" to nextDueDateMillis.coerceAtLeast(0L),
    "walletLocalId" to walletId?.takeIf { it >= 0L },
    "reminderEnabled" to reminderEnabled,
    "reminderDaysBefore" to reminderDaysBefore.coerceIn(0, 30),
    "status" to status,
    "note" to note.take(500),
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>

@Suppress("UNCHECKED_CAST")
internal fun LoanEntity.toFirestoreUpdateMap(): Map<String, Any> = mapOf(
    "direction" to direction,
    "sourceType" to sourceType,
    "counterpartyName" to counterpartyName.take(100),
    "title" to title.take(120),
    "principalAmount" to principalAmount.coerceAtLeast(1L),
    "monthlyFee" to monthlyFee.coerceAtLeast(0L),
    "totalInstallments" to totalInstallments.coerceIn(1, 600),
    "paidInstallments" to paidInstallments.coerceIn(0, 600),
    "paidAmount" to paidAmount.coerceAtLeast(0L),
    "monthlyDueDay" to monthlyDueDay.coerceIn(1, 31),
    "startDateMillis" to startDateMillis.coerceAtLeast(0L),
    "nextDueDateMillis" to nextDueDateMillis.coerceAtLeast(0L),
    "walletLocalId" to walletId?.takeIf { it >= 0L },
    "reminderEnabled" to reminderEnabled,
    "reminderDaysBefore" to reminderDaysBefore.coerceIn(0, 30),
    "status" to status,
    "note" to note.take(500),
    "updatedAt" to FieldValue.serverTimestamp()
).filterValues { it != null } as Map<String, Any>


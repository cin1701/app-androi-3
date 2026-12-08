package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.entity.AutoRuleEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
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

package com.example.data.remote

import android.content.Context
import androidx.room.withTransaction
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AutoRuleEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.WalletEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Cần đăng nhập Google trước khi đồng bộ Firestore.")
    }

    private fun userRoot(uid: String) = db.collection("users").document(uid)

    fun observeRemoteTransactions(userId: String): Flow<List<RemoteTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/transactions"
        emitAll(
            userRoot(uid).collection("transactions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RemoteTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertWallet(wallet: WalletEntity): Result<Unit> {
        val docId = "w_${wallet.id}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/wallets/$docId"
        return try {
            val uid = requireUserId()
            require(wallet.name.isNotBlank()) { "Tên ví không được để trống" }
            val ref = userRoot(uid).collection("wallets").document(docId)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(wallet.toFirestoreUpdateMap()).await()
            } else {
                ref.set(wallet.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertCategory(category: CategoryEntity): Result<Unit> {
        val docId = "c_${category.id}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/categories/$docId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("categories").document(docId)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(category.toFirestoreUpdateMap()).await()
            } else {
                ref.set(category.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertTransaction(tx: TransactionEntity): Result<Unit> {
        val docId = "t_${tx.id}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$docId"
        return try {
            val uid = requireUserId()
            require(tx.amount > 0L) { "Số tiền phải lớn hơn 0" }
            val ref = userRoot(uid).collection("transactions").document(docId)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(tx.toFirestoreUpdateMap()).await()
            } else {
                ref.set(tx.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(localId: Long): Result<Unit> {
        val docId = "t_$localId"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/transactions/$docId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("transactions").document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertBudget(budget: BudgetEntity): Result<Unit> {
        val docId = "b_${budget.id}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/budgets/$docId"
        return try {
            val uid = requireUserId()
            require(budget.amountLimit > 0L) { "Hạn mức phải lớn hơn 0" }
            val ref = userRoot(uid).collection("budgets").document(docId)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(budget.toFirestoreUpdateMap()).await()
            } else {
                ref.set(budget.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBudget(localId: Long): Result<Unit> {
        val docId = "b_$localId"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/budgets/$docId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("budgets").document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertAutoRule(rule: AutoRuleEntity): Result<Unit> {
        val docId = "r_${rule.id}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/autoRules/$docId"
        return try {
            val uid = requireUserId()
            require(rule.keyword.isNotBlank()) { "Từ khóa không được để trống" }
            val ref = userRoot(uid).collection("autoRules").document(docId)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(rule.toFirestoreUpdateMap()).await()
            } else {
                ref.set(rule.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAutoRule(localId: Long): Result<Unit> {
        val docId = "r_$localId"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/autoRules/$docId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("autoRules").document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun upsertLoan(loan: LoanEntity): Result<Unit> {
        val docId = "l_${loan.id}"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/loans/$docId"
        return try {
            val uid = requireUserId()
            require(loan.principalAmount > 0L) { "Số tiền gốc phải lớn hơn 0" }
            val ref = userRoot(uid).collection("loans").document(docId)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(loan.toFirestoreUpdateMap()).await()
            } else {
                ref.set(loan.toFirestoreCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLoan(localId: Long): Result<Unit> {
        val docId = "l_$localId"
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/loans/$docId"
        return try {
            val uid = requireUserId()
            val ref = userRoot(uid).collection("loans").document(docId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bidirectionalSync(localDb: AppDatabase): Result<Int> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val root = userRoot(uid)

            // 1. Pull remote collections
            currentPath = "users/$uid/wallets"
            val remoteWallets = root.collection("wallets").get().await()
                .toObjects(RemoteWallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            currentPath = "users/$uid/categories"
            val remoteCategories = root.collection("categories").get().await()
                .toObjects(RemoteCategory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            currentPath = "users/$uid/transactions"
            val remoteTxs = root.collection("transactions").get().await()
                .toObjects(RemoteTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            currentPath = "users/$uid/budgets"
            val remoteBudgets = root.collection("budgets").get().await()
                .toObjects(RemoteBudget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            currentPath = "users/$uid/autoRules"
            val remoteRules = root.collection("autoRules").get().await()
                .toObjects(RemoteAutoRule::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            currentPath = "users/$uid/loans"
            val remoteLoans = root.collection("loans").get().await()
                .toObjects(RemoteLoan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)

            // 2. Merge missing remote items into Room
            val localWallets = localDb.walletDao().getAllWalletsOnce()
            val localCats = localDb.categoryDao().getAllCategoriesOnce()
            val localTxs = localDb.transactionDao().getAllTransactionsOnce()
            val localBudgets = localDb.budgetDao().getAllBudgetsOnce()
            val localRules = localDb.autoRuleDao().getAllRulesOnce()
            val localLoans = localDb.loanDao().getAllLoansOnce()

            val localWalletIds = localWallets.map { it.id }.toSet()
            val localCatIds = localCats.map { it.id }.toSet()
            val localTxIds = localTxs.map { it.id }.toSet()
            val localBudgetIds = localBudgets.map { it.id }.toSet()
            val localRuleIds = localRules.map { it.id }.toSet()
            val localLoanIds = localLoans.map { it.id }.toSet()

            localDb.withTransaction {
                val newWallets = remoteWallets.filter { it.localId > 0L && it.localId !in localWalletIds }.map { it.toEntity() }
                if (newWallets.isNotEmpty()) localDb.walletDao().insertAll(newWallets)

                val newCats = remoteCategories.filter { it.localId > 0L && it.localId !in localCatIds }.map { it.toEntity() }
                if (newCats.isNotEmpty()) localDb.categoryDao().insertAll(newCats)

                val newTxs = remoteTxs.filter { it.localId > 0L && it.localId !in localTxIds }.map { it.toEntity() }
                if (newTxs.isNotEmpty()) localDb.transactionDao().insertAll(newTxs)

                val newBudgets = remoteBudgets.filter { it.localId > 0L && it.localId !in localBudgetIds }.map { it.toEntity() }
                if (newBudgets.isNotEmpty()) localDb.budgetDao().insertAll(newBudgets)

                val newRules = remoteRules.filter { it.localId > 0L && it.localId !in localRuleIds }.map { it.toEntity() }
                if (newRules.isNotEmpty()) localDb.autoRuleDao().insertAll(newRules)

                val newLoans = remoteLoans.filter { it.localId > 0L && it.localId !in localLoanIds }.map { it.toEntity() }
                if (newLoans.isNotEmpty()) localDb.loanDao().insertAll(newLoans)
            }

            // 3. Push local items missing on Firestore
            var uploadedCount = 0
            val remoteWalletIds = remoteWallets.map { it.localId }.toSet()
            val remoteCatIds = remoteCategories.map { it.localId }.toSet()
            val remoteTxIds = remoteTxs.map { it.localId }.toSet()
            val remoteBudgetIds = remoteBudgets.map { it.localId }.toSet()
            val remoteRuleIds = remoteRules.map { it.localId }.toSet()
            val remoteLoanIds = remoteLoans.map { it.localId }.toSet()

            localWallets.filter { it.id !in remoteWalletIds }.forEach {
                if (upsertWallet(it).isSuccess) uploadedCount++
            }
            localCats.filter { it.id !in remoteCatIds }.forEach {
                if (upsertCategory(it).isSuccess) uploadedCount++
            }
            localTxs.filter { it.id !in remoteTxIds }.forEach {
                if (upsertTransaction(it).isSuccess) uploadedCount++
            }
            localBudgets.filter { it.id !in remoteBudgetIds }.forEach {
                if (upsertBudget(it).isSuccess) uploadedCount++
            }
            localRules.filter { it.id !in remoteRuleIds }.forEach {
                if (upsertAutoRule(it).isSuccess) uploadedCount++
            }
            localLoans.filter { it.id !in remoteLoanIds }.forEach {
                if (upsertLoan(it).isSuccess) uploadedCount++
            }

            Result.success(uploadedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }
}

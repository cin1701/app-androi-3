package com.example.ui.viewmodel

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiFinanceRepository
import com.example.ai.AiParsedReceipt
import com.example.data.local.AppDatabase
import com.example.data.local.entity.AutoRuleEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.CategoryType
import com.example.data.local.entity.NotificationLogEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionSource
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.TransactionWithDetails
import com.example.data.local.entity.WalletEntity
import com.example.data.preferences.AppPreferences
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.repository.ExpenseRepository
import com.example.util.Formatters
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class CategoryBreakdownItem(
    val categoryId: Long,
    val name: String,
    val colorHex: String,
    val iconName: String,
    val amount: Long,
    val percent: Float
)

data class MonthlyBarItem(
    val monthYear: String,
    val label: String,
    val income: Long,
    val expense: Long
)

data class BudgetProgressItem(
    val budget: BudgetEntity,
    val categoryName: String,
    val colorHex: String,
    val spent: Long,
    val progress: Float
)

sealed interface AiTaskState {
    data object Idle : AiTaskState
    data object Loading : AiTaskState
    data class Streaming(val text: String) : AiTaskState
    data class Success(val message: String) : AiTaskState
    data class Error(val message: String) : AiTaskState
}

sealed interface CloudSyncState {
    data object Idle : CloudSyncState
    data object Syncing : CloudSyncState
    data class Synced(val uploadedCount: Int, val timestampMillis: Long) : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

data class MainUiState(
    val activeWallets: List<WalletEntity> = emptyList(),
    val allWallets: List<WalletEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val allTransactions: List<TransactionWithDetails> = emptyList(),
    val pendingTransactions: List<TransactionWithDetails> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val autoRules: List<AutoRuleEntity> = emptyList(),
    val notificationLogs: List<NotificationLogEntity> = emptyList(),
    val hideBalances: Boolean = false,
    val selectedMonthYear: String = Formatters.currentMonthYear(),
    val totalBalance: Long = 0L,
    val monthlyIncome: Long = 0L,
    val monthlyExpense: Long = 0L,
    val monthlyBudgetLimit: Long = 0L,
    val safeDailyLimit: Long = 0L,
    val remainingDaysInMonth: Int = Formatters.remainingDaysInCurrentMonth(),
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val sixMonthSeries: List<MonthlyBarItem> = emptyList(),
    val budgetProgressList: List<BudgetProgressItem> = emptyList(),
    val aiQuickAddState: AiTaskState = AiTaskState.Idle,
    val aiInsightState: AiTaskState = AiTaskState.Idle,
    val receiptPrefill: AiParsedReceipt? = null,
    val cloudSyncState: CloudSyncState = CloudSyncState.Idle
)

class MainViewModel(
    private val db: AppDatabase,
    private val prefs: AppPreferences,
    private val widgetUpdater: () -> Unit,
    private val firestoreRepo: FirestoreSyncRepository?,
    private val currentUserId: String?
) : ViewModel() {
    private val repo = ExpenseRepository(db)
    private val aiRepo = AiFinanceRepository()

    private val selectedMonthYear = MutableStateFlow(Formatters.currentMonthYear())
    private val aiQuickAddState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    private val aiInsightState = MutableStateFlow<AiTaskState>(AiTaskState.Idle)
    private val receiptPrefill = MutableStateFlow<AiParsedReceipt?>(null)
    private val cloudSyncState = MutableStateFlow<CloudSyncState>(CloudSyncState.Idle)
    private val snackbarMessage = MutableStateFlow<String?>(null)
    private var lastDeletedTransaction: TransactionEntity? = null

    val messageFlow: StateFlow<String?> = snackbarMessage

    init {
        if (firestoreRepo != null && currentUserId != null) {
            syncNow(showSuccessToast = false)
            observeCloudTransactions(firestoreRepo, currentUserId)
        }
    }

    private fun observeCloudTransactions(repoRemote: FirestoreSyncRepository, userId: String) {
        viewModelScope.launch {
            repoRemote.observeRemoteTransactions(userId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    cloudSyncState.value = CloudSyncState.Error(
                        firestoreError?.localizedMessage ?: error.localizedMessage ?: "Không thể lắng nghe dữ liệu cloud"
                    )
                }
                .collect { remoteTxs ->
                    val existingIds = db.transactionDao().getAllTransactionsOnce().map { it.id }.toSet()
                    val incomingMissing = remoteTxs
                        .filter { it.localId > 0L && it.localId !in existingIds }
                        .map { it.toEntity() }
                    if (incomingMissing.isNotEmpty()) {
                        db.transactionDao().insertAll(incomingMissing)
                    }
                }
        }
    }

    fun syncNow(showSuccessToast: Boolean = true) {
        val remote = firestoreRepo ?: return
        if (currentUserId == null) return
        viewModelScope.launch {
            cloudSyncState.value = CloudSyncState.Syncing
            remote.bidirectionalSync(db)
                .onSuccess { count ->
                    cloudSyncState.value = CloudSyncState.Synced(
                        uploadedCount = count,
                        timestampMillis = System.currentTimeMillis()
                    )
                    if (showSuccessToast) {
                        snackbarMessage.value = if (count > 0) {
                            "Đã đồng bộ $count mục lên đám mây"
                        } else {
                            "Dữ liệu đã được đồng bộ mới nhất"
                        }
                    }
                }
                .onFailure { error ->
                    val msg = error.localizedMessage ?: "Đồng bộ thất bại"
                    cloudSyncState.value = CloudSyncState.Error(msg)
                    if (showSuccessToast) {
                        snackbarMessage.value = "Lỗi đồng bộ: $msg"
                    }
                }
        }
    }

    private val baseDataFlow = combine(
        repo.activeWallets,
        repo.allWallets,
        repo.categories,
        repo.transactionsWithDetails,
        repo.pendingTransactions
    ) { activeWallets, allWallets, categories, txs, pending ->
        BaseDataTuple(activeWallets, allWallets, categories, txs, pending)
    }

    private val secondaryDataFlow = combine(
        repo.autoRules,
        repo.notificationLogs,
        prefs.hideBalances,
        selectedMonthYear
    ) { rules, logs, hide, month ->
        SecondaryDataTuple(rules, logs, hide, month)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val budgetsForMonthFlow = selectedMonthYear.flatMapLatest { month ->
        repo.observeBudgets(month)
    }

    private val aiStateFlow = combine(
        aiQuickAddState,
        aiInsightState,
        receiptPrefill,
        prefs.lastAiInsight
    ) { quick, insight, receipt, savedInsight ->
        AiTuple(quick, insight, receipt, savedInsight)
    }

    val uiState: StateFlow<MainUiState> = combine(
        baseDataFlow,
        secondaryDataFlow,
        budgetsForMonthFlow,
        aiStateFlow,
        cloudSyncState
    ) { base, secondary, budgets, ai, syncState ->
        val month = secondary.selectedMonthYear
        val (monthStart, monthEnd) = Formatters.monthDateRange(month)

        val totalBalance = base.activeWallets.sumOf { it.balance }
        val monthTxs = base.allTransactions.filter { it.transaction.transactionDate in monthStart..monthEnd }
        val monthlyIncome = monthTxs
            .filter { it.transaction.type == TransactionType.INCOME.name }
            .sumOf { it.transaction.amount }
        val monthlyExpense = monthTxs
            .filter { it.transaction.type == TransactionType.EXPENSE.name }
            .sumOf { it.transaction.amount }

        val totalBudget = budgets.firstOrNull { it.categoryId == null }?.amountLimit ?: 0L
        val remainingDays = Formatters.remainingDaysInCurrentMonth()
        val safeDailyLimit = if (totalBudget > 0L) {
            (totalBudget - monthlyExpense).coerceAtLeast(0L) / remainingDays
        } else 0L

        // Sync home screen widget snapshot when current month matches
        if (month == Formatters.currentMonthYear()) {
            prefs.saveWidgetSnapshot(safeDailyLimit, monthlyExpense, totalBudget > 0L)
            widgetUpdater()
        }

        // Category breakdown
        val expenseByCategory = monthTxs
            .filter { it.transaction.type == TransactionType.EXPENSE.name }
            .groupBy { it.category?.id ?: -1L }
        val breakdown = expenseByCategory.map { (catId, list) ->
            val firstCat = list.firstOrNull()?.category
            val sum = list.sumOf { it.transaction.amount }
            val pct = if (monthlyExpense > 0L) (sum.toFloat() / monthlyExpense.toFloat()) else 0f
            CategoryBreakdownItem(
                categoryId = catId,
                name = firstCat?.name ?: "Chờ phân loại",
                colorHex = firstCat?.colorHex ?: "#D97706",
                iconName = firstCat?.iconName ?: "category",
                amount = sum,
                percent = pct
            )
        }.sortedByDescending { it.amount }

        // 6-month series
        val sixMonths = buildSixMonthSeries(month, base.allTransactions)

        // Budget progress
        val catMap = base.categories.associateBy { it.id }
        val budgetProgress = budgets.map { budget ->
            val spent = if (budget.categoryId == null) {
                monthlyExpense
            } else {
                monthTxs.filter {
                    it.transaction.type == TransactionType.EXPENSE.name &&
                        it.transaction.categoryId == budget.categoryId
                }.sumOf { it.transaction.amount }
            }
            val cat = budget.categoryId?.let { catMap[it] }
            val progress = if (budget.amountLimit > 0L) spent.toFloat() / budget.amountLimit.toFloat() else 0f
            BudgetProgressItem(
                budget = budget,
                categoryName = cat?.name ?: "Tổng chi tiêu tháng",
                colorHex = cat?.colorHex ?: "#0F6B5E",
                spent = spent,
                progress = progress
            )
        }

        val resolvedInsightState = if (ai.insightState is AiTaskState.Idle && ai.savedInsight.isNotBlank()) {
            AiTaskState.Success(ai.savedInsight)
        } else {
            ai.insightState
        }

        MainUiState(
            activeWallets = base.activeWallets,
            allWallets = base.allWallets,
            categories = base.categories,
            allTransactions = base.allTransactions,
            pendingTransactions = base.pendingTransactions,
            budgets = budgets,
            autoRules = secondary.rules,
            notificationLogs = secondary.logs,
            hideBalances = secondary.hideBalances,
            selectedMonthYear = month,
            totalBalance = totalBalance,
            monthlyIncome = monthlyIncome,
            monthlyExpense = monthlyExpense,
            monthlyBudgetLimit = totalBudget,
            safeDailyLimit = safeDailyLimit,
            remainingDaysInMonth = remainingDays,
            categoryBreakdown = breakdown,
            sixMonthSeries = sixMonths,
            budgetProgressList = budgetProgress,
            aiQuickAddState = ai.quickAddState,
            aiInsightState = resolvedInsightState,
            receiptPrefill = ai.receiptPrefill,
            cloudSyncState = syncState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    private fun buildSixMonthSeries(
        anchorMonthYear: String,
        allTxs: List<TransactionWithDetails>
    ): List<MonthlyBarItem> {
        val parts = anchorMonthYear.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val ymFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFmt = SimpleDateFormat("'T'M", Locale("vi", "VN"))
        val months = (5 downTo 0).map { offset ->
            val c = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
            ymFmt.format(c.time) to labelFmt.format(c.time)
        }
        return months.map { (ym, label) ->
            val (start, end) = Formatters.monthDateRange(ym)
            val inMonth = allTxs.filter { it.transaction.transactionDate in start..end }
            MonthlyBarItem(
                monthYear = ym,
                label = label,
                income = inMonth.filter { it.transaction.type == TransactionType.INCOME.name }.sumOf { it.transaction.amount },
                expense = inMonth.filter { it.transaction.type == TransactionType.EXPENSE.name }.sumOf { it.transaction.amount }
            )
        }
    }

    private suspend fun syncWalletsById(vararg walletIds: Long?) {
        val remote = firestoreRepo ?: return
        walletIds.filterNotNull().distinct().forEach { id ->
            db.walletDao().getWalletById(id)?.let { wallet ->
                remote.upsertWallet(wallet)
            }
        }
    }

    fun toggleHideBalances() {
        viewModelScope.launch {
            prefs.setHideBalances(!uiState.value.hideBalances)
        }
    }

    fun shiftMonth(delta: Int) {
        val parts = selectedMonthYear.value.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: return
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: return) - 1
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        selectedMonthYear.value = SimpleDateFormat("yyyy-MM", Locale.US).format(cal.time)
    }

    fun saveTransaction(
        existingId: Long = 0L,
        amount: Long,
        type: TransactionType,
        walletId: Long,
        toWalletId: Long?,
        categoryId: Long?,
        note: String,
        transactionDate: Long,
        source: TransactionSource = TransactionSource.MANUAL
    ) {
        viewModelScope.launch {
            if (amount <= 0L) {
                snackbarMessage.value = "Vui lòng nhập số tiền lớn hơn 0"
                return@launch
            }
            val entity = TransactionEntity(
                id = existingId,
                amount = amount,
                type = type.name,
                walletId = walletId,
                toWalletId = if (type == TransactionType.TRANSFER) toWalletId else null,
                categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
                note = note.trim(),
                transactionDate = transactionDate,
                source = source.name,
                status = TransactionStatus.CONFIRMED.name,
                createdAt = System.currentTimeMillis()
            )
            val finalEntity = if (existingId == 0L) {
                val newId = repo.insertTransaction(entity)
                snackbarMessage.value = "Đã lưu giao dịch ${Formatters.formatVnd(amount)}"
                entity.copy(id = newId)
            } else {
                repo.updateTransaction(entity)
                snackbarMessage.value = "Đã cập nhật giao dịch"
                entity
            }
            receiptPrefill.value = null
            firestoreRepo?.upsertTransaction(finalEntity)
                ?.onFailure { snackbarMessage.value = "Đã lưu máy, lỗi đồng bộ cloud: ${it.localizedMessage ?: "Thử lại"}" }
            syncWalletsById(finalEntity.walletId, finalEntity.toWalletId)
        }
    }

    fun deleteTransaction(txId: Long) {
        viewModelScope.launch {
            val deleted = repo.deleteTransaction(txId)
            lastDeletedTransaction = deleted
            if (deleted != null) {
                snackbarMessage.value = "Đã xóa giao dịch"
                firestoreRepo?.deleteTransaction(txId)
                    ?.onFailure { snackbarMessage.value = "Đã xóa trên máy, lỗi đồng bộ cloud" }
                syncWalletsById(deleted.walletId, deleted.toWalletId)
            }
        }
    }

    fun undoDeleteTransaction() {
        val deleted = lastDeletedTransaction ?: return
        viewModelScope.launch {
            val newId = repo.insertTransaction(deleted.copy(id = 0L))
            val restored = deleted.copy(id = newId)
            lastDeletedTransaction = null
            snackbarMessage.value = "Đã khôi phục giao dịch"
            firestoreRepo?.upsertTransaction(restored)
            syncWalletsById(restored.walletId, restored.toWalletId)
        }
    }

    fun assignPendingCategory(transactionId: Long, categoryId: Long) {
        viewModelScope.launch {
            repo.assignCategoryAndConfirm(transactionId, categoryId)
            snackbarMessage.value = "Đã phân loại giao dịch"
            db.transactionDao().getById(transactionId)?.let { updated ->
                firestoreRepo?.upsertTransaction(updated)
            }
        }
    }

    fun parseAndAddNaturalLanguage(input: String) {
        if (input.isBlank()) return
        viewModelScope.launch {
            aiQuickAddState.value = AiTaskState.Loading
            try {
                val wallets = repo.getAllActiveWalletsOnce()
                val categories = repo.getAllCategoriesOnce()
                val parsed = aiRepo.parseNaturalLanguageTransactions(
                    input = input.trim(),
                    walletNames = wallets.map { it.name },
                    categoryNames = categories.map { it.name }
                )
                if (parsed.isEmpty()) {
                    aiQuickAddState.value = AiTaskState.Error("Không tìm thấy khoản thu/chi hợp lệ trong câu vừa nhập.")
                    return@launch
                }

                var count = 0
                val affectedWalletIds = mutableSetOf<Long>()
                parsed.forEach { item ->
                    val sourceWallet = wallets.firstOrNull {
                        it.name.equals(item.walletName, ignoreCase = true) ||
                            it.name.contains(item.walletName, ignoreCase = true)
                    } ?: wallets.first()

                    val targetWallet = if (item.type == TransactionType.TRANSFER && !item.toWalletName.isNullOrBlank()) {
                        wallets.firstOrNull {
                            it.id != sourceWallet.id &&
                                (it.name.equals(item.toWalletName, ignoreCase = true) ||
                                    it.name.contains(item.toWalletName, ignoreCase = true))
                        } ?: wallets.firstOrNull { it.id != sourceWallet.id }
                    } else null

                    val catType = if (item.type == TransactionType.INCOME) CategoryType.INCOME.name else CategoryType.EXPENSE.name
                    val matchedCategory = categories.firstOrNull {
                        it.name.equals(item.categoryName, ignoreCase = true)
                    } ?: categories.firstOrNull { it.type == catType }

                    val entity = TransactionEntity(
                        amount = item.amount,
                        type = if (item.type == TransactionType.TRANSFER && targetWallet == null) TransactionType.EXPENSE.name else item.type.name,
                        walletId = sourceWallet.id,
                        toWalletId = targetWallet?.id,
                        categoryId = if (item.type == TransactionType.TRANSFER && targetWallet != null) null else matchedCategory?.id,
                        note = item.note,
                        transactionDate = System.currentTimeMillis(),
                        source = TransactionSource.AI_TEXT.name,
                        status = TransactionStatus.CONFIRMED.name
                    )
                    val newId = repo.insertTransaction(entity)
                    firestoreRepo?.upsertTransaction(entity.copy(id = newId))
                    affectedWalletIds.add(sourceWallet.id)
                    targetWallet?.id?.let { affectedWalletIds.add(it) }
                    count++
                }
                syncWalletsById(*affectedWalletIds.toTypedArray())
                aiQuickAddState.value = AiTaskState.Success("AI đã ghi tự động $count giao dịch!")
            } catch (e: TimeoutCancellationException) {
                aiQuickAddState.value = AiTaskState.Error("AI phản hồi quá lâu. Vui lòng thử lại.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aiQuickAddState.value = AiTaskState.Error(e.localizedMessage ?: "Không thể phân tích câu nhập.")
            }
        }
    }

    fun clearAiQuickAddState() {
        aiQuickAddState.value = AiTaskState.Idle
    }

    fun scanReceiptImage(bitmap: Bitmap, onReady: () -> Unit) {
        viewModelScope.launch {
            aiQuickAddState.value = AiTaskState.Loading
            try {
                val categories = repo.getAllCategoriesOnce().filter { it.type == CategoryType.EXPENSE.name }
                val parsed = aiRepo.parseReceiptImage(bitmap, categories.map { it.name })
                receiptPrefill.value = parsed
                aiQuickAddState.value = AiTaskState.Idle
                onReady()
            } catch (e: TimeoutCancellationException) {
                aiQuickAddState.value = AiTaskState.Error("Quét hóa đơn quá thời gian chờ. Vui lòng thử lại.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aiQuickAddState.value = AiTaskState.Error(e.localizedMessage ?: "Không đọc được hóa đơn.")
            }
        }
    }

    fun clearReceiptPrefill() {
        receiptPrefill.value = null
    }

    fun generateMonthlyAiInsight() {
        val state = uiState.value
        viewModelScope.launch {
            aiInsightState.value = AiTaskState.Loading
            try {
                val topCategories = state.categoryBreakdown.take(5).joinToString("\n") {
                    "- ${it.name}: ${Formatters.formatVnd(it.amount)} (${(it.percent * 100).toInt()}%)"
                }
                val summary = """
                    Tháng: ${Formatters.formatMonthLabel(state.selectedMonthYear)}
                    Tổng thu: ${Formatters.formatVnd(state.monthlyIncome)}
                    Tổng chi: ${Formatters.formatVnd(state.monthlyExpense)}
                    Ngân sách đặt ra: ${if (state.monthlyBudgetLimit > 0) Formatters.formatVnd(state.monthlyBudgetLimit) else "Chưa đặt"}
                    Chi tiết theo danh mục:
                    $topCategories
                """.trimIndent()

                val full = aiRepo.streamMonthlyInsight(summary) { partial ->
                    aiInsightState.value = AiTaskState.Streaming(partial)
                }
                if (full.isNotBlank()) {
                    prefs.setLastAiInsight(full)
                    aiInsightState.value = AiTaskState.Success(full)
                } else {
                    aiInsightState.value = AiTaskState.Error("AI không trả về phân tích.")
                }
            } catch (e: TimeoutCancellationException) {
                aiInsightState.value = AiTaskState.Error("AI phản hồi quá lâu. Vui lòng thử lại.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                aiInsightState.value = AiTaskState.Error(e.localizedMessage ?: "Lỗi khi phân tích chi tiêu.")
            }
        }
    }

    fun retryNotificationWithAi(log: NotificationLogEntity) {
        viewModelScope.launch {
            try {
                val parsed = aiRepo.parseNotificationWithAi("${log.title.orEmpty()}\n${log.content}")
                if (parsed == null) {
                    snackbarMessage.value = "AI xác nhận đây không phải thông báo biến động số dư."
                    return@launch
                }
                val wallets = repo.findWalletsByPackage(log.packageName).ifEmpty { repo.getAllActiveWalletsOnce() }
                val wallet = wallets.first()
                val matchedCat = repo.matchAutoRuleCategoryId(parsed.note)
                val entity = TransactionEntity(
                    amount = parsed.amount,
                    type = parsed.type.name,
                    walletId = wallet.id,
                    categoryId = matchedCat,
                    note = parsed.note,
                    transactionDate = log.receivedAt,
                    source = TransactionSource.NOTIFICATION.name,
                    status = if (matchedCat != null) TransactionStatus.CONFIRMED.name else TransactionStatus.PENDING_CATEGORY.name
                )
                val newId = repo.insertTransaction(entity)
                firestoreRepo?.upsertTransaction(entity.copy(id = newId))
                syncWalletsById(wallet.id)
                snackbarMessage.value = "AI đã khôi phục giao dịch ${Formatters.formatVnd(parsed.amount)}"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                snackbarMessage.value = e.localizedMessage ?: "AI không thể bóc tách thông báo này"
            }
        }
    }

    fun saveWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            val savedId = repo.saveWallet(wallet)
            val finalWallet = if (wallet.id == 0L) wallet.copy(id = savedId) else wallet
            snackbarMessage.value = "Đã lưu ví ${finalWallet.name}"
            firestoreRepo?.upsertWallet(finalWallet)
                ?.onFailure { snackbarMessage.value = "Đã lưu ví trên máy, lỗi đồng bộ cloud" }
        }
    }

    fun archiveWallet(wallet: WalletEntity) {
        viewModelScope.launch {
            repo.archiveOrDeleteWallet(wallet)
            snackbarMessage.value = "Đã ẩn ví ${wallet.name}"
            firestoreRepo?.upsertWallet(wallet.copy(isArchived = true))
        }
    }

    fun saveBudget(categoryId: Long?, amountLimit: Long, alertPercent: Int = 80) {
        viewModelScope.launch {
            val month = selectedMonthYear.value
            val existing = uiState.value.budgets.firstOrNull { it.categoryId == categoryId }
            val budget = BudgetEntity(
                id = existing?.id ?: 0L,
                categoryId = categoryId,
                amountLimit = amountLimit,
                monthYear = month,
                alertPercent = alertPercent
            )
            val savedId = repo.saveBudget(budget)
            val finalBudget = if (budget.id == 0L) budget.copy(id = savedId) else budget
            snackbarMessage.value = "Đã lưu ngân sách"
            firestoreRepo?.upsertBudget(finalBudget)
                ?.onFailure { snackbarMessage.value = "Đã lưu ngân sách trên máy, lỗi đồng bộ cloud" }
        }
    }

    fun deleteBudget(id: Long) {
        viewModelScope.launch {
            repo.deleteBudget(id)
            snackbarMessage.value = "Đã xóa ngân sách"
            firestoreRepo?.deleteBudget(id)
        }
    }

    fun saveAutoRule(keyword: String, categoryId: Long) {
        if (keyword.isBlank()) return
        viewModelScope.launch {
            val rule = AutoRuleEntity(
                keyword = keyword.trim().uppercase(),
                categoryId = categoryId,
                priority = 10
            )
            val savedId = repo.saveAutoRule(rule)
            snackbarMessage.value = "Đã thêm quy tắc \"$keyword\""
            firestoreRepo?.upsertAutoRule(rule.copy(id = savedId))
        }
    }

    fun deleteAutoRule(id: Long) {
        viewModelScope.launch {
            repo.deleteAutoRule(id)
            firestoreRepo?.deleteAutoRule(id)
        }
    }

    fun clearNotificationLogs() {
        viewModelScope.launch {
            repo.clearNotificationLogs()
            snackbarMessage.value = "Đã xóa nhật ký thông báo"
        }
    }

    suspend fun exportBackupJson(): String = repo.exportToJson()

    fun importBackupJson(json: String) {
        viewModelScope.launch {
            try {
                repo.importFromJson(json)
                if (firestoreRepo != null) {
                    snackbarMessage.value = "Khôi phục dữ liệu thành công! Đang đồng bộ..."
                    syncNow(showSuccessToast = false)
                } else {
                    snackbarMessage.value = "Khôi phục dữ liệu thành công!"
                }
            } catch (e: Exception) {
                snackbarMessage.value = "Lỗi khôi phục: ${e.localizedMessage ?: "File không hợp lệ"}"
            }
        }
    }

    fun consumeMessage() {
        snackbarMessage.value = null
    }

    private data class BaseDataTuple(
        val activeWallets: List<WalletEntity>,
        val allWallets: List<WalletEntity>,
        val categories: List<CategoryEntity>,
        val allTransactions: List<TransactionWithDetails>,
        val pendingTransactions: List<TransactionWithDetails>
    )

    private data class SecondaryDataTuple(
        val rules: List<AutoRuleEntity>,
        val logs: List<NotificationLogEntity>,
        val hideBalances: Boolean,
        val selectedMonthYear: String
    )

    private data class AiTuple(
        val quickAddState: AiTaskState,
        val insightState: AiTaskState,
        val receiptPrefill: AiParsedReceipt?,
        val savedInsight: String
    )
}

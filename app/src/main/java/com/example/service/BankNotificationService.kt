package com.example.service

import android.app.Notification
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import com.example.data.local.AppDatabase
import com.example.data.local.entity.NotificationLogEntity
import com.example.data.local.entity.NotificationParseStatus
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionSource
import com.example.data.local.entity.TransactionStatus
import com.example.data.local.entity.TransactionType
import com.example.data.local.entity.WalletEntity
import com.example.data.preferences.AppPreferences
import com.example.data.repository.ExpenseRepository
import com.example.service.parser.BankParserRegistry
import com.example.service.parser.CurrencyParser
import com.example.service.parser.ParsedBankTransaction
import com.example.util.Formatters
import com.example.widget.DailyLimitWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class BankNotificationService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val statusBarNotif = sbn ?: return
        val packageName = statusBarNotif.packageName ?: return

        if (!BankParserRegistry.isSupportedPackage(packageName)) return
        val notification = statusBarNotif.notification ?: return
        if ((notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return

        val extras = notification.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.trim()
        val normalText = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim()
        val body = bigText?.takeIf { it.isNotBlank() } ?: normalText.orEmpty()

        val combined = "$title\n$body".trim()
        if (combined.isBlank()) return

        serviceScope.launch {
            processNotification(
                packageName = packageName,
                title = title,
                body = body,
                postTime = statusBarNotif.postTime
            )
        }
    }

    private suspend fun processNotification(
        packageName: String,
        title: String,
        body: String,
        postTime: Long
    ) {
        val db = AppDatabase.getInstance(applicationContext)
        val repo = ExpenseRepository(db)
        val fullText = "$title\n$body".trim()

        // Android 15+ sensitive content hidden check
        if (fullText.contains("Sensitive notification content hidden", ignoreCase = true) ||
            fullText.contains("Nội dung thông báo nhạy cảm đã bị ẩn", ignoreCase = true)
        ) {
            repo.insertNotificationLog(
                NotificationLogEntity(
                    packageName = packageName,
                    title = title,
                    content = body,
                    receivedAt = postTime,
                    parseStatus = NotificationParseStatus.FAILED.name,
                    errorMessage = "Android 15+ ẩn nội dung nhạy cảm. Cần cấp quyền RECEIVE_SENSITIVE_NOTIFICATIONS qua ADB."
                )
            )
            return
        }

        if (CurrencyParser.looksLikeOtpOrPromo(fullText)) {
            repo.insertNotificationLog(
                NotificationLogEntity(
                    packageName = packageName,
                    title = title,
                    content = body,
                    receivedAt = postTime,
                    parseStatus = NotificationParseStatus.IGNORED_NON_TRANSACTION.name,
                    errorMessage = "Bỏ qua OTP hoặc thông báo không chứa biến động số dư"
                )
            )
            return
        }

        val minuteBucket = postTime / 60_000L
        val hash = Formatters.sha256("$packageName|$title|$body|$minuteBucket")
        if (repo.isDuplicateNotificationHash(hash)) {
            repo.insertNotificationLog(
                NotificationLogEntity(
                    packageName = packageName,
                    title = title,
                    content = body,
                    receivedAt = postTime,
                    parseStatus = NotificationParseStatus.IGNORED_DUPLICATE.name
                )
            )
            return
        }

        val parsed = BankParserRegistry.parse(packageName, title, body)
        if (parsed == null) {
            repo.insertNotificationLog(
                NotificationLogEntity(
                    packageName = packageName,
                    title = title,
                    content = body,
                    receivedAt = postTime,
                    parseStatus = NotificationParseStatus.FAILED.name,
                    errorMessage = "Regex chưa khớp định dạng thông báo này"
                )
            )
            return
        }

        saveParsedTransaction(repo, packageName, parsed, postTime, hash, title, body)
    }

    private suspend fun saveParsedTransaction(
        repo: ExpenseRepository,
        packageName: String,
        parsed: ParsedBankTransaction,
        postTime: Long,
        hash: String,
        title: String,
        body: String
    ) {
        val wallet = resolveOrCreateWallet(repo, packageName, parsed.accountSuffix)

        val mergedAsTransfer = repo.tryMergeInternalTransfer(
            incomingType = parsed.type,
            amount = parsed.amount,
            incomingWalletId = wallet.id,
            timestampMillis = postTime,
            note = parsed.note,
            hash = hash
        )
        if (mergedAsTransfer) {
            repo.insertNotificationLog(
                NotificationLogEntity(
                    packageName = packageName,
                    title = title,
                    content = body,
                    receivedAt = postTime,
                    parseStatus = NotificationParseStatus.SUCCESS.name,
                    errorMessage = "Đã tự động gộp thành giao dịch Chuyển ví"
                )
            )
            refreshWidgetSnapshot(repo)
            return
        }

        val matchedCategoryId = repo.matchAutoRuleCategoryId(parsed.note)
        val status = if (matchedCategoryId != null) {
            TransactionStatus.CONFIRMED.name
        } else {
            TransactionStatus.PENDING_CATEGORY.name
        }

        repo.insertTransaction(
            TransactionEntity(
                amount = parsed.amount,
                type = parsed.type.name,
                walletId = wallet.id,
                categoryId = matchedCategoryId,
                note = parsed.note,
                transactionDate = postTime,
                source = TransactionSource.NOTIFICATION.name,
                rawNotificationHash = hash,
                status = status,
                createdAt = System.currentTimeMillis()
            )
        )

        repo.insertNotificationLog(
            NotificationLogEntity(
                packageName = packageName,
                title = title,
                content = body,
                receivedAt = postTime,
                parseStatus = NotificationParseStatus.SUCCESS.name
            )
        )
        refreshWidgetSnapshot(repo)
    }

    private suspend fun resolveOrCreateWallet(
        repo: ExpenseRepository,
        packageName: String,
        suffix: String?
    ): WalletEntity {
        val linked = repo.findWalletsByPackage(packageName)
        if (linked.isNotEmpty()) {
            if (!suffix.isNullOrBlank()) {
                linked.firstOrNull { it.accountSuffix == suffix }?.let { return it }
            }
            return linked.first()
        }

        val bankInfo = BankParserRegistry.findBankInfo(packageName)
        if (bankInfo != null) {
            val newWallet = WalletEntity(
                name = bankInfo.displayName,
                type = bankInfo.walletType.name,
                balance = 0L,
                initialBalance = 0L,
                linkedPackageName = bankInfo.packageName,
                accountSuffix = suffix,
                iconName = when (bankInfo.walletType) {
                    com.example.data.local.entity.WalletType.E_WALLET -> "smartphone"
                    com.example.data.local.entity.WalletType.CREDIT -> "credit_card"
                    else -> "account_balance"
                },
                colorHex = bankInfo.defaultColorHex
            )
            val newId = repo.saveWallet(newWallet)
            return newWallet.copy(id = newId)
        }

        return repo.getAllActiveWalletsOnce().first()
    }

    private suspend fun refreshWidgetSnapshot(repo: ExpenseRepository) {
        try {
            val month = Formatters.currentMonthYear()
            val (start, end) = Formatters.monthDateRange(month)
            // Compute latest daily limit from database
            val db = AppDatabase.getInstance(applicationContext)
            val budgets = db.budgetDao().getBudgetsForMonthOnce(month)
            val totalBudget = budgets.firstOrNull { it.categoryId == null }?.amountLimit ?: 0L
            val txs = db.transactionDao().getAllTransactionsOnce()
            val monthSpent = txs.filter {
                it.type == TransactionType.EXPENSE.name && it.transactionDate in start..end
            }.sumOf { it.amount }
            val dailyLimit = if (totalBudget > 0L) {
                (totalBudget - monthSpent).coerceAtLeast(0L) / Formatters.remainingDaysInCurrentMonth()
            } else {
                0L
            }
            AppPreferences(applicationContext).saveWidgetSnapshot(dailyLimit, monthSpent, totalBudget > 0L)
            DailyLimitWidgetProvider.updateAllWidgets(applicationContext)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update widget snapshot", e)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "BankNotifService"

        fun isNotificationAccessEnabled(context: Context): Boolean {
            val cn = ComponentName(context, BankNotificationService::class.java)
            val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            return flat?.split(":")?.any {
                ComponentName.unflattenFromString(it) == cn
            } == true
        }
    }
}

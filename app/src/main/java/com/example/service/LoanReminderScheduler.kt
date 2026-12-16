package com.example.service

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.entity.LoanDirection
import com.example.data.local.entity.LoanEntity
import com.example.data.local.entity.monthlyInstallmentAmount
import com.example.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar

object LoanReminderScheduler {
    const val ACTION_CHECK_LOAN_REMINDERS = "com.example.ACTION_CHECK_LOAN_REMINDERS"
    const val ACTION_OPEN_LOANS = "com.example.ACTION_OPEN_LOANS"
    private const val CHANNEL_ID = "loan_reminders"
    private const val ALARM_REQUEST_CODE = 4201
    private const val PREFS_NAME = "loan_reminder_prefs"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.loan_reminder_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = context.getString(R.string.loan_reminder_channel_desc)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleDailyReminderCheck(context: Context) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return

        val intent = Intent(appContext, LoanReminderReceiver::class.java).apply {
            action = ACTION_CHECK_LOAN_REMINDERS
        }
        val pendingIntent = PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_MONTH, 1)
            }
        }

        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            cal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    suspend fun checkAndNotifyDueLoans(
        context: Context,
        forceLoanId: Long? = null
    ) {
        val appContext = context.applicationContext
        ensureNotificationChannel(appContext)
        if (!hasNotificationPermission(appContext)) return

        val loans = AppDatabase.getInstance(appContext).loanDao().getActiveReminderLoansOnce()
        if (loans.isEmpty()) return

        val now = System.currentTimeMillis()
        val todayBucket = Formatters.dayBucketStart(now)
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nm = NotificationManagerCompat.from(appContext)

        loans.forEach { loan ->
            val daysLeft = Formatters.daysUntilDue(loan.nextDueDateMillis, now)
            val threshold = loan.reminderDaysBefore.coerceIn(0, 30)
            if (daysLeft <= threshold) {
                val notifyKey = "notified_${loan.id}_$todayBucket"
                val alreadyShown = prefs.getBoolean(notifyKey, false)
                if (!alreadyShown || forceLoanId == loan.id) {
                    val posted = postLoanNotification(appContext, nm, loan, daysLeft)
                    if (posted) {
                        prefs.edit().putBoolean(notifyKey, true).apply()
                    }
                }
            }
        }
    }

    private fun postLoanNotification(
        context: Context,
        nm: NotificationManagerCompat,
        loan: LoanEntity,
        daysLeft: Int
    ): Boolean {
        if (!hasNotificationPermission(context)) return false

        val isBorrow = loan.direction == LoanDirection.BORROW.name
        val statusPrefix = when {
            daysLeft < 0 -> "Quá hạn ${-daysLeft} ngày"
            daysLeft == 0 -> "Đến hạn hôm nay"
            else -> "Còn $daysLeft ngày đến hạn"
        }
        val title = if (isBorrow) {
            "$statusPrefix: Trả ${loan.title}"
        } else {
            "$statusPrefix: Thu nợ ${loan.title}"
        }

        val amountDue = loan.monthlyInstallmentAmount()
        val feeNote = if (loan.monthlyFee > 0L) {
            " (gồm phí ${Formatters.formatVnd(loan.monthlyFee)}/tháng)"
        } else ""
        val body = if (isBorrow) {
            "Cần thanh toán ${Formatters.formatVnd(amountDue)} cho ${loan.counterpartyName}$feeNote."
        } else {
            "Nhắc thu ${Formatters.formatVnd(amountDue)} từ ${loan.counterpartyName}."
        }

        val openIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_LOANS
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            (loan.id.toInt() and 0xFFFF) + 7000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_loan_reminder)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .build()

        return try {
            nm.notify((loan.id.toInt() and 0xFFFF) + 9000, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

class LoanReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != LoanReminderScheduler.ACTION_CHECK_LOAN_REMINDERS
        ) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                LoanReminderScheduler.scheduleDailyReminderCheck(context)
                LoanReminderScheduler.checkAndNotifyDueLoans(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

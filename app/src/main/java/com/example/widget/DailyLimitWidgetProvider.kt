package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.AppPreferences
import com.example.util.Formatters

class DailyLimitWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        const val ACTION_QUICK_ADD = "com.aistudio.sothuchi.ACTION_QUICK_ADD"
        const val ACTION_SCAN_RECEIPT = "com.aistudio.sothuchi.ACTION_SCAN_RECEIPT"

        fun updateAllWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, DailyLimitWidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val (dailyLimit, monthSpent, hasBudget) = AppPreferences(context).readWidgetSnapshot()
            val views = RemoteViews(context.packageName, R.layout.widget_daily_limit)

            val amountText = if (hasBudget) {
                Formatters.formatVnd(dailyLimit)
            } else {
                "Chưa đặt hạn mức"
            }
            views.setTextViewText(R.id.widget_amount, amountText)
            views.setTextViewText(
                R.id.widget_subtitle,
                "Đã chi tháng này: ${Formatters.formatVnd(monthSpent)}"
            )

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                context,
                1001,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openPending)

            val quickAddIntent = Intent(context, MainActivity::class.java).apply {
                action = ACTION_QUICK_ADD
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val addPending = PendingIntent.getActivity(
                context,
                1002,
                quickAddIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_add_button, addPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}

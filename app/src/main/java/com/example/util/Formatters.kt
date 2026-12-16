package com.example.util

import java.security.MessageDigest
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Formatters {
    private val vnSymbols = DecimalFormatSymbols(Locale("vi", "VN")).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }
    private val vndFormat = DecimalFormat("#,###", vnSymbols)

    fun formatVnd(amount: Long, showSign: Boolean = false, isExpense: Boolean = false): String {
        val absText = vndFormat.format(kotlin.math.abs(amount))
        val prefix = when {
            showSign && isExpense -> "-"
            showSign && amount > 0 -> "+"
            amount < 0 -> "-"
            else -> ""
        }
        return "$prefix$absText đ"
    }

    fun formatCompactVnd(amount: Long): String {
        val abs = kotlin.math.abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            abs >= 1_000_000_000L -> String.format(Locale("vi", "VN"), "%s%.1f tỷ", sign, abs / 1_000_000_000.0)
            abs >= 1_000_000L -> String.format(Locale("vi", "VN"), "%s%.1ftr", sign, abs / 1_000_000.0)
            abs >= 1_000L -> "${sign}${abs / 1_000L}k"
            else -> "${sign}${abs}đ"
        }
    }

    fun currentMonthYear(timeMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM", Locale.US).format(Date(timeMillis))
    }

    fun formatMonthLabel(monthYear: String): String {
        return try {
            val parsed = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthYear)
            if (parsed != null) SimpleDateFormat("'Tháng' MM/yyyy", Locale("vi", "VN")).format(parsed) else monthYear
        } catch (_: Exception) {
            monthYear
        }
    }

    fun formatDayHeader(timeMillis: Long): String {
        val cal = Calendar.getInstance()
        val todayYear = cal.get(Calendar.YEAR)
        val todayDay = cal.get(Calendar.DAY_OF_YEAR)

        val target = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val targetYear = target.get(Calendar.YEAR)
        val targetDay = target.get(Calendar.DAY_OF_YEAR)

        val datePart = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN")).format(Date(timeMillis))
        return when {
            todayYear == targetYear && todayDay == targetDay -> "Hôm nay, $datePart"
            todayYear == targetYear && todayDay - 1 == targetDay -> "Hôm qua, $datePart"
            else -> SimpleDateFormat("EEEE, dd/MM/yyyy", Locale("vi", "VN")).format(Date(timeMillis))
                .replaceFirstChar { it.uppercase() }
        }
    }

    fun formatTime(timeMillis: Long): String {
        return SimpleDateFormat("HH:mm", Locale.US).format(Date(timeMillis))
    }

    fun formatDateTime(timeMillis: Long): String {
        return SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).format(Date(timeMillis))
    }

    fun formatDateShort(timeMillis: Long): String {
        return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(Date(timeMillis))
    }

    fun computeNextDueDateMillis(dueDay: Int, fromTimeMillis: Long = System.currentTimeMillis()): Long {
        val clampedDay = dueDay.coerceIn(1, 31)
        val cal = Calendar.getInstance().apply {
            timeInMillis = fromTimeMillis
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val currentDay = cal.get(Calendar.DAY_OF_MONTH)
        if (currentDay > clampedDay) {
            cal.add(Calendar.MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, clampedDay.coerceAtMost(maxDay))
        return cal.timeInMillis
    }

    fun advanceMonthKeepingDay(currentDueMillis: Long, monthlyDueDay: Int): Long {
        val clampedDay = monthlyDueDay.coerceIn(1, 31)
        val cal = Calendar.getInstance().apply {
            timeInMillis = currentDueMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, 1)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, clampedDay.coerceAtMost(maxDay))
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun daysUntilDue(dueDateMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val dueStart = dayBucketStart(dueDateMillis)
        val todayStart = dayBucketStart(nowMillis)
        return ((dueStart - todayStart) / 86_400_000L).toInt()
    }

    fun monthDateRange(monthYear: String): Pair<Long, Long> {
        val parts = monthYear.split("-")
        val year = parts.getOrNull(0)?.toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
        val month = (parts.getOrNull(1)?.toIntOrNull() ?: (Calendar.getInstance().get(Calendar.MONTH) + 1)) - 1
        val start = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val end = (start.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
            add(Calendar.MILLISECOND, -1)
        }
        return start.timeInMillis to end.timeInMillis
    }

    fun remainingDaysInCurrentMonth(): Int {
        val cal = Calendar.getInstance()
        val today = cal.get(Calendar.DAY_OF_MONTH)
        val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (maxDays - today + 1).coerceAtLeast(1)
    }

    fun dayBucketStart(timeMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            this.timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

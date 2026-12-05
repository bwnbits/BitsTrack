package com.ar.bitstrack.data

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object UsageHistory {
    private const val PREFS_NAME = "network_stats_prefs"
    private const val DAILY_USAGE_PREFIX = "daily_usage_"
    private const val HISTORY_DAYS = 90
    private const val KEY_MONTHLY_BYTES = "monthly_bytes"
    private const val KEY_LAST_MONTH = "last_month"
    private const val KEY_LAST_DATE = "last_date"

    data class Summary(
        val todayBytes: Long,
        val last7DaysBytes: Long,
        val thisMonthBytes: Long
    )

    fun dateKey(timeMillis: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timeMillis))

    fun recordToday(context: Context, totalBytes: Long) {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val todayKey = dateKey(System.currentTimeMillis())
        val oldestDate = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -HISTORY_DAYS)
        }
        val oldestKey = dateKey(oldestDate.timeInMillis)
        val editor = preferences.edit().putLong(DAILY_USAGE_PREFIX + todayKey, totalBytes)

        preferences.all.keys
            .filter { it.startsWith(DAILY_USAGE_PREFIX) && it.removePrefix(DAILY_USAGE_PREFIX) < oldestKey }
            .forEach(editor::remove)

        editor.apply()
    }

    fun getSummary(context: Context, nowMillis: Long = System.currentTimeMillis()): Summary {
        val preferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dailyTotals = preferences.all.mapNotNull { (key, value) ->
            if (key.startsWith(DAILY_USAGE_PREFIX) && value is Long) {
                key.removePrefix(DAILY_USAGE_PREFIX) to value
            } else {
                null
            }
        }.toMap()
        val summary = summarize(dailyTotals, nowMillis)
        val today = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val monthKey = dateKey(nowMillis).substring(0, 7)
        val savedDate = preferences.getString(KEY_LAST_DATE, null)
        val savedMonthMatches = if (savedDate != null) {
            savedDate.startsWith(monthKey)
        } else {
            preferences.getInt(KEY_LAST_MONTH, -1) == today.get(Calendar.MONTH)
        }
        val existingMonthlyTotal = if (savedMonthMatches) {
            preferences.getLong(KEY_MONTHLY_BYTES, 0)
        } else {
            0
        }

        return summary.copy(thisMonthBytes = maxOf(summary.thisMonthBytes, existingMonthlyTotal))
    }

    fun summarize(dailyTotals: Map<String, Long>, nowMillis: Long): Summary {
        val today = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayKey = dateKey(nowMillis)
        val last7DaysStart = today.clone() as Calendar
        last7DaysStart.add(Calendar.DAY_OF_YEAR, -6)
        val monthStart = today.clone() as Calendar
        monthStart.set(Calendar.DAY_OF_MONTH, 1)

        return Summary(
            todayBytes = dailyTotals[todayKey] ?: 0L,
            last7DaysBytes = sumBetween(dailyTotals, last7DaysStart, today),
            thisMonthBytes = sumBetween(dailyTotals, monthStart, today)
        )
    }

    private fun sumBetween(
        dailyTotals: Map<String, Long>,
        startDate: Calendar,
        endDate: Calendar
    ): Long {
        val currentDate = startDate.clone() as Calendar
        val endKey = dateKey(endDate.timeInMillis)
        var total = 0L
        while (dateKey(currentDate.timeInMillis) <= endKey) {
            total += dailyTotals[dateKey(currentDate.timeInMillis)] ?: 0L
            currentDate.add(Calendar.DAY_OF_YEAR, 1)
        }
        return total
    }
}

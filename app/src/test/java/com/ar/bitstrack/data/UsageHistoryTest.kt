package com.ar.bitstrack.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class UsageHistoryTest {
    @Test
    fun summaryIncludesOnlyTheTrailingSevenDaysAndCurrentMonthThroughToday() {
        val today = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.MAY, 3, 12, 0)
        }
        val totals = mapOf(
            "2026-04-26" to 5L,
            "2026-04-27" to 10L,
            "2026-04-28" to 20L,
            "2026-04-29" to 30L,
            "2026-04-30" to 40L,
            "2026-05-01" to 50L,
            "2026-05-02" to 60L,
            "2026-05-03" to 70L,
            "2026-05-04" to 100L
        )

        val summary = UsageHistory.summarize(totals, today.timeInMillis)

        assertEquals(70L, summary.todayBytes)
        assertEquals(280L, summary.last7DaysBytes)
        assertEquals(180L, summary.thisMonthBytes)
    }

    @Test
    fun summaryReturnsZeroForPeriodsWithoutRecordedUsage() {
        val today = Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.JANUARY, 1, 0, 0)
        }

        val summary = UsageHistory.summarize(emptyMap(), today.timeInMillis)

        assertEquals(0L, summary.todayBytes)
        assertEquals(0L, summary.last7DaysBytes)
        assertEquals(0L, summary.thisMonthBytes)
    }
}

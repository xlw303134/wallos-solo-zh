package com.wallosapp.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class StartTotalsTest {
    private val today = LocalDate.parse("2027-12-12")
    private fun entry(start: LocalDate?) = StatItem("AI", 31.0, Cycle.MONTHS, 1,
        today.plusMonths(1), true, false, listOf("A", "B"), "CNY", startDate = start)

    @Test fun countsOnceThroughToday() {
        val totals = startTotals(listOf(entry(today), entry(today.minusMonths(1)), entry(today.minusYears(1)),
            entry(today.plusDays(1)), entry(null), entry(today).copy(inactive = true)), today)
        assertEquals(31.0, totals.monthly, 0.001)
        assertEquals(62.0, totals.yearly, 0.001)
        assertEquals(1.0, totals.daily, 0.001)
        assertEquals(listOf(15.5, 15.5), totals.byCategory.map { it.monthly })
    }

    @Test fun onlyNewStartsAcrossYearBoundary() {
        val totals = startTotals(listOf(entry(today), entry(today.plusMonths(1)), entry(today.plusMonths(3)),
            entry(today.plusMonths(4)), entry(today.plusMonths(2)).copy(inactive = true)), today)
        assertEquals(listOf(31.0, 0.0, 31.0), totals.projection.map { it.total })
        assertEquals(31.0, totals.yearly, 0.001)
    }
}

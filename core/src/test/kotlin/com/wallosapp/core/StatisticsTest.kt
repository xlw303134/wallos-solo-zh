package com.wallosapp.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatisticsTest {

    private val today = LocalDate.parse("2027-03-10")

    private fun item(
        name: String, price: Double?, cycle: Cycle = Cycle.MONTHS, next: String = "2027-03-20",
        autoRenew: Boolean = true, inactive: Boolean = false, categories: List<String> = emptyList(),
    ) = StatItem(name, price, cycle, 1, LocalDate.parse(next), autoRenew, inactive, categories, "EUR")

    @Test
    fun totalsSplitsAndExtremes() {
        val result = statistics(
            listOf(
                item("Video", 10.0, categories = listOf("Fun", "Home")),
                item("Domain", 24.0, Cycle.YEARS, next = "2027-08-01", autoRenew = false),
                item("Weekly box", 5.0, Cycle.WEEKS, next = "2027-03-12"),
                item("Lifetime", 99.0, Cycle.ONE_TIME),
                item("Old", 8.0, inactive = true),
                item("Foreign", null),
            ),
            today,
        )
        // The one without a rate counts, but adds no money.
        assertEquals(4, result.activeCount)
        assertEquals(10.0 + 2.0 + 21.75, result.monthly, 0.001)
        assertEquals(result.monthly / 3, result.averageMonthly, 0.001)
        assertEquals("Weekly box", result.mostExpensive!!.name)
        assertEquals("Domain", result.cheapest!!.name)
        // 20 March once, and 12, 19 and 26 March for the weekly one.
        assertEquals(10.0 + 15.0, result.dueThisMonth, 0.001)
        assertEquals(1, result.manualRenewals)
        assertEquals(1, result.notConverted)
        assertEquals(result.monthly, result.byCategory.sumOf { it.monthly }, 0.001)
        assertEquals(5.0, result.byCategory.first { it.name == "Fun" }.monthly, 0.001)
    }
}

package com.wallosapp.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetTest {

    @Test
    fun periodsMatchTheServer() {
        javaClass.getResource("/server_periods.tsv")!!.readText().trim().lines().forEach { line ->
            val (type, anchor, second, today, start, end) = line.split("\t").let { Row(it) }
            val budget = Budget(type = PeriodType.fromId(type), anchor = LocalDate.parse(anchor), secondDay = second.toInt())
            assertEquals(line, Period(LocalDate.parse(start), LocalDate.parse(end)), budget.periodAt(LocalDate.parse(today)))
        }
    }

    private class Row(val cells: List<String>) {
        operator fun component1() = cells[0]
        operator fun component2() = cells[1]
        operator fun component3() = cells[2]
        operator fun component4() = cells[3]
        operator fun component5() = cells[4]
        operator fun component6() = cells[5]
    }

    @Test
    fun aBudgetSurvivesItsJson() {
        val budget = Budget(100.0, 40.5, PeriodType.FORTNIGHTLY, LocalDate.of(2027, 2, 1), 31, true)
        assertEquals(budget, Budget.fromJson(budget.toJson()))
        assertEquals(Budget(), Budget.fromJson(null))
        assertEquals(false, Budget().scopes(LocalDate.of(2027, 2, 10)))
    }
}

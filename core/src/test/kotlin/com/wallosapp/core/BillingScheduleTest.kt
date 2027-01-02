package com.wallosapp.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BillingScheduleTest {
    @Test fun monthlyDaySelection() {
        val start = LocalDate.of(2027, 1, 10)
        assertEquals(start.plusDays(2), BillingSchedule.nextMonthly(start, 12))
        assertEquals(start.plusMonths(1), BillingSchedule.nextMonthly(start, 10))
        assertEquals(LocalDate.of(2027, 2, 5), BillingSchedule.nextMonthly(start, 5))
        assertEquals(LocalDate.of(2028, 1, 1), BillingSchedule.nextMonthly(LocalDate.of(2027, 12, 31), 1))
    }

    @Test fun shortMonthKeepsSelectedDay() {
        for (year in 2027..2028) for (day in 28..31) {
            val feb = BillingSchedule.nextMonthly(LocalDate.of(year, 1, 31), day)
            val anchor = BillingSchedule.monthlyAnchor(feb, day)
            assertEquals(LocalDate.of(year, 3, day), BillingSchedule.shift(feb, 1, Cycle.MONTHS, 1, anchor))
        }
    }

    @Test
    fun manualRenewalDates() {
        val jan = LocalDate.of(2027, 1, 31)
        val feb = LocalDate.of(2027, 2, 28)
        fun renew(date: LocalDate, now: LocalDate, periods: Int) =
            BillingSchedule.manualRenewal(date, 1, Cycle.MONTHS, now, periods, jan)
        assertEquals(feb, renew(jan, jan.minusDays(5), 1))
        assertEquals(jan.plusMonths(3), renew(jan, jan, 3))
        assertEquals(jan.plusMonths(2), renew(feb, feb, 1))
        assertEquals(jan.plusMonths(2), renew(jan, feb, 1))
        assertEquals(jan.plusYears(1), renew(jan, jan, 12))
        assertNull(renew(jan, jan, 0))
        assertNull(BillingSchedule.manualRenewal(jan, 1, Cycle.ONE_TIME, jan, 1, null))
    }


    @Test
    fun matchesTheServer() {
        val lines = javaClass.getResource("/billing_fixtures.tsv")!!.readText().trim().lines()
        assertEquals(3000, lines.size)
        for (line in lines) {
            val f = line.split('\t')
            fun date(i: Int) = f[i].takeIf { it.isNotEmpty() }?.let(LocalDate::parse)
            val cycle = Cycle.fromId(f[0].toInt())!!
            val every = f[1].toInt()
            val next = date(2)!!
            val anchor = date(3)
            val today = date(4)!!

            assertEquals(line, date(7)!! to date(8)!!, BillingSchedule.period(next, cycle, every, anchor, today))
            assertEquals(line, f[9] == "1", BillingSchedule.isPaidThisCycle(date(5), next, cycle, every, anchor, today))
            assertEquals(line, f[10].toInt(), BillingSchedule.progressPercent(next, cycle, every, anchor, today))
            assertEquals(line, date(11), BillingSchedule.advance(next, every, cycle, today, false, anchor))
            assertEquals(line, date(12), BillingSchedule.advance(next, every, cycle, today, true, anchor))
            assertEquals(line, date(13), BillingSchedule.anchorDate(date(6), next, cycle, every))
            assertEquals(line, date(14), BillingSchedule.currentAnchor(anchor, next))
        }
    }

    @Test
    fun paymentDatesMatchTheServer() {
        val lines = javaClass.getResource("/occurrence_fixtures.tsv")!!.readText().trimEnd('\n').lines()
        assertEquals(1500, lines.size)
        for (line in lines) {
            val f = line.split('\t')
            val dates = f[7].split(',').filter { it.isNotEmpty() }.map(LocalDate::parse)
            val result = BillingSchedule.occurrences(
                LocalDate.parse(f[2]), Cycle.fromId(f[0].toInt())!!, f[1].toInt(),
                f[3].takeIf { it.isNotEmpty() }?.let(LocalDate::parse), f[4] == "1",
                LocalDate.parse(f[5]), LocalDate.parse(f[6]),
            )
            assertEquals(line, dates, result)
        }
    }

    @Test
    fun monthEndReturnsAfterAShortMonth() {
        val january = LocalDate.parse("2027-01-31")
        val february = BillingSchedule.advance(january, 1, Cycle.MONTHS, january, renew = true, anchor = january)!!
        assertEquals(LocalDate.parse("2027-02-28"), february)
        assertEquals(LocalDate.parse("2027-03-31"), BillingSchedule.advance(february, 1, Cycle.MONTHS, february, true, january))
    }

    @Test
    fun unusableSchedulesDoNotAdvance() {
        val day = LocalDate.parse("2027-01-01")
        assertNull(BillingSchedule.advance(day, 0, Cycle.MONTHS, day))
        assertNull(BillingSchedule.advance(day, 1, Cycle.ONE_TIME, day))
        assertNull(BillingSchedule.advance(LocalDate.parse("0001-01-01"), 1, Cycle.DAYS, day))
    }

    @Test
    fun monthlyCostEstimates() {
        assertEquals(10.0, pricePerMonth(120.0, Cycle.YEARS, 1), 0.001)
        assertEquals(43.5, pricePerMonth(10.0, Cycle.WEEKS, 1), 0.001)
        assertEquals(0.0, pricePerMonth(10.0, Cycle.ONE_TIME, 1), 0.001)
        assertNull(toMainCurrency(10.0, null))
        assertEquals(5.0, toMainCurrency(10.0, 2.0)!!, 0.001)
    }
}

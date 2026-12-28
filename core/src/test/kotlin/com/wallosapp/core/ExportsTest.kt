package com.wallosapp.core

import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportsTest {

    private val item = ExportItem(
        id = 4, name = "Films, and \"more\"", price = 1234.5, symbol = "$", cycle = Cycle.MONTHS, frequency = 3,
        nextPayment = LocalDate.of(2027, 1, 31), categories = listOf("A", "B"), notes = "one\ntwo; é".repeat(1),
    )

    @Test
    fun theListAsTheWebExportsIt() {
        val csv = subscriptionsCsv(listOf(item))
        assertTrue(csv.startsWith("\uFEFFName,Payment Cycle,Next Payment,Renewal,"))
        assertTrue(csv.contains("\"Films  and \"\"more\"\"\",Every 3 Months,2027-01-31,Automatic,A / B,$1234.5,\"one\ntwo; é\""))
        assertTrue(subscriptionsJson(listOf(item)).contains("\"Payment Cycle\":\"Every 3 Months\""))
    }
}

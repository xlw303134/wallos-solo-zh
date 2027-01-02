package com.wallosapp.core

import java.time.LocalDate
import java.time.YearMonth

data class StartTotals(
    val monthly: Double,
    val yearly: Double,
    val activeCount: Int,
    val daily: Double,
    val notConverted: Int,
    val byCategory: List<Share>,
    val projection: List<MonthTotal>,
)

/** Each enabled subscription contributes its price once, on its recorded start date. */
fun startTotals(items: List<StatItem>, today: LocalDate): StartTotals {
    val month = YearMonth.from(today)
    val enabled = items.filterNot { it.inactive }
    val dated = enabled.filter { it.startDate != null }
    val started = dated.filter { it.startDate!! <= today && it.startDate.year == today.year }
    val current = started.filter { it.startDate!!.month == today.month }
    val monthly = current.sumOf { it.price ?: 0.0 }
    val categories = mutableMapOf<String?, Double>()
    for (item in current) {
        val price = item.price ?: continue
        val names = item.categories.distinct().ifEmpty { listOf(null) }
        for (name in names) categories[name] = (categories[name] ?: 0.0) + price / names.size
    }
    val upcoming = (1L..3L).map { offset ->
        val target = month.plusMonths(offset)
        MonthTotal(target, dated.filter { YearMonth.from(it.startDate!!) == target }.sumOf { it.price ?: 0.0 })
    }
    return StartTotals(
        monthly, started.sumOf { it.price ?: 0.0 },
        enabled.count { it.startDate == null || it.startDate <= today },
        monthly / today.lengthOfMonth(),
        dated.count { it.price == null && (it in started || YearMonth.from(it.startDate!!) in month.plusMonths(1)..month.plusMonths(3)) },
        categories.map { Share(it.key, it.value) }.sortedByDescending { it.monthly }, upcoming,
    )
}

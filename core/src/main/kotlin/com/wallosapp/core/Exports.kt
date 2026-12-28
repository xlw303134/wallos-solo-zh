package com.wallosapp.core

import java.time.LocalDate
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Local backup of the subscription list. */

data class ExportItem(
    val id: Long,
    val name: String,
    val price: Double,
    val symbol: String,
    val cycle: Cycle,
    val frequency: Int,
    val nextPayment: LocalDate,
    val autoRenew: Boolean = true,
    val inactive: Boolean = false,
    val notify: Boolean = false,
    val notifyDaysBefore: Int? = null,
    val cancellationDate: LocalDate? = null,
    val categories: List<String> = emptyList(),
    val notes: String = "",
    val url: String = "",
)

private fun cycleText(cycle: Cycle, frequency: Int): String {
    val (name, many) = when (cycle) {
        Cycle.DAYS -> "Daily" to "Days"
        Cycle.WEEKS -> "Weekly" to "Weeks"
        Cycle.MONTHS -> "Monthly" to "Months"
        Cycle.YEARS -> "Yearly" to "Years"
        Cycle.ONE_TIME -> return "One-time"
    }
    return if (frequency == 1) name else "Every $frequency $many"
}

private fun plain(price: Double) = price.toBigDecimal().stripTrailingZeros().toPlainString()

/** The web export's columns, in its order. It takes commas out of the text. */
private fun columns(item: ExportItem): List<Pair<String, String>> {
    fun String.flat() = replace(',', ' ')
    return listOf(
        "Name" to item.name.flat(),
        "Payment Cycle" to cycleText(item.cycle, item.frequency),
        "Next Payment" to item.nextPayment.toString(),
        "Renewal" to if (item.autoRenew) "Automatic" else "Manual",
        "Category" to item.categories.joinToString(" / ").flat(),
        "Price" to item.symbol + plain(item.price),
        "Notes" to item.notes.flat(),
        "URL" to item.url,
        "State" to if (item.inactive) "Disabled" else "Enabled",
        "Notifications" to if (item.notify) "Enabled" else "Disabled",
        "Cancellation Date" to item.cancellationDate?.toString().orEmpty(),
        "Active" to if (item.inactive) "No" else "Yes",
    )
}

fun subscriptionsJson(items: List<ExportItem>): String = JsonArray(
    items.map { item -> buildJsonObject { columns(item).forEach { (key, value) -> put(key, value) } } },
).toString()

/** With the mark that tells Excel the file is UTF-8. */
fun subscriptionsCsv(items: List<ExportItem>): String {
    fun field(value: String) =
        if (value.any { it == '"' || it == ',' || it == '\r' || it == '\n' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
    val header = columns(ExportItem(0, "", 0.0, "", Cycle.MONTHS, 1, LocalDate.EPOCH)).map { it.first }
    val rows = listOf(header) + items.map { item -> columns(item).map { it.second } }
    return "\uFEFF" + rows.joinToString("\n") { row -> row.joinToString(",", transform = ::field) }
}

package com.wallosapp.core

import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

/*
 * The web app's custom colour theme, as 0xRRGGBB, and the arithmetic that keeps
 * whatever is picked readable.
 */

fun parseHexColor(text: String): Int? =
    text.trim().removePrefix("#").takeIf { it.length == 6 && it.all { c -> c.digitToIntOrNull(16) != null } }?.toInt(16)

fun hexColor(color: Int): String = "#" + (color and 0xFFFFFF).toString(16).padStart(6, '0')

/** [amount] of [other] mixed into [color], from 0 (none) to 1 (all). */
fun mixColors(color: Int, other: Int, amount: Double): Int = listOf(16, 8, 0).fold(0) { out, shift ->
    val from = color shr shift and 0xFF
    val to = other shr shift and 0xFF
    out or ((from + (to - from) * amount).roundToInt().coerceIn(0, 255) shl shift)
}

private fun luminance(color: Int): Double {
    fun channel(shift: Int): Double {
        val value = (color shr shift and 0xFF) / 255.0
        return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
}

/** The contrast ratio of WCAG, from 1 to 21. */
fun contrast(a: Int, b: Int): Double {
    val (low, high) = listOf(luminance(a), luminance(b)).sorted()
    return (high + 0.05) / (low + 0.05)
}

/** [color], moved towards black or white only as far as it takes to read as text on [page]. */
fun readableOn(color: Int, page: Int, ratio: Double = 4.5): Int {
    val end = if (contrast(0x000000, page) > contrast(0xFFFFFF, page)) 0x000000 else 0xFFFFFF
    return (0..20).asSequence().map { mixColors(color, end, it / 20.0) }.firstOrNull { contrast(it, page) >= ratio } ?: end
}

data class CustomColors(val main: Int, val accent: Int, val hover: Int) {
    fun encode() = "CUSTOM " + listOf(main, accent, hover).joinToString(" ", transform = ::hexColor)

    companion object {
        /** What the web app starts a custom theme from. */
        val DEFAULT = CustomColors(0x0000FF, 0x00FFFF, 0x00008B)

        /** Null when [text] is not a stored custom theme. */
        fun decode(text: String?): CustomColors? {
            val parts = text?.split(' ')?.takeIf { it.size == 4 && it[0] == "CUSTOM" } ?: return null
            val (main, accent, hover) = parts.drop(1).map { parseHexColor(it) ?: return null }
            return CustomColors(main, accent, hover)
        }
    }
}

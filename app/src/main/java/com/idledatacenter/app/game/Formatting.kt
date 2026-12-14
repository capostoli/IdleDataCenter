package com.idledatacenter.app.game

import java.util.Locale
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/** Number and time formatting shared by the engine and the UI. */
object Fmt {
    private val SUFFIXES = arrayOf(
        "", "K", "M", "B", "T", "Qa", "Qi", "Sx", "Sp", "Oc", "No", "Dc",
        "UDc", "DDc", "TDc", "QaDc", "QiDc", "SxDc", "SpDc", "OcDc", "NoDc", "Vg",
    )

    /** 1234567 -> "1.23M" (or "1.23e6" in scientific notation). Always three significant digits. */
    fun number(value: Double, scientific: Boolean = false): String {
        if (value.isNaN()) return "0"
        if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
        if (value < 0) return "-" + number(-value, scientific)
        if (value < 999.5) return small(value)

        val exponent = floor(log10(value)).toInt()
        var group = exponent / 3
        if (scientific || group >= SUFFIXES.size) return scientific(value, exponent)

        var mantissa = value / 10.0.pow(group * 3)
        if (mantissa >= 999.5) {
            mantissa /= 1000.0
            group++
            if (group >= SUFFIXES.size) return scientific(value, exponent)
        }
        val pattern = when {
            mantissa < 9.995 -> "%.2f"
            mantissa < 99.95 -> "%.1f"
            else -> "%.0f"
        }
        return String.format(Locale.US, pattern, mantissa) + SUFFIXES[group]
    }

    private fun scientific(value: Double, exponent: Int): String {
        var exp = exponent
        var mantissa = value / 10.0.pow(exp)
        if (mantissa >= 9.995) {
            mantissa /= 10.0
            exp++
        }
        return String.format(Locale.US, "%.2fe%d", mantissa, exp)
    }

    private fun small(value: Double): String = when {
        value >= 100.0 || value == floor(value) -> String.format(Locale.US, "%.0f", value)
        value >= 10.0 -> String.format(Locale.US, "%.1f", value)
        else -> String.format(Locale.US, "%.2f", value)
    }

    /** 0.4 -> "0.4s", 75 -> "1m 15s", 7260 -> "2h 01m", 90000 -> "1d 1h". */
    fun duration(seconds: Double): String {
        val clamped = max(seconds, 0.0)
        if (clamped < 1.0) return String.format(Locale.US, "%.1fs", clamped)
        val total = floor(clamped).toLong()
        val days = total / 86_400
        val hours = (total % 86_400) / 3_600
        val minutes = (total % 3_600) / 60
        val secs = total % 60
        return when {
            days > 0 -> "${days}d ${hours}h"
            hours > 0 -> String.format(Locale.US, "%dh %02dm", hours, minutes)
            minutes > 0 -> String.format(Locale.US, "%dm %02ds", minutes, secs)
            else -> "${secs}s"
        }
    }

    /** 0.26 -> "+26%". */
    fun percent(fraction: Double): String {
        val pct = fraction * 100.0
        return if (pct < 1000.0) "+${String.format(Locale.US, "%.0f", pct)}%" else "+${number(pct)}%"
    }
}

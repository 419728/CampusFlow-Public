package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat

object ScoreFormatUtils {
    /**
     * Formats an exam score/average string by rounding to [maxDigits] decimal places with HALF_UP.
     * Automatically strips trailing zeros (e.g. "84.666666" -> "84.67", "85.00" -> "85", "85.50" -> "85.5").
     * Returns [fallback] if empty or null.
     */
    fun formatScoreDecimal(raw: String?, maxDigits: Int = 2, fallback: String = "--"): String {
        if (raw.isNullOrBlank() || raw.trim() == "null" || raw.trim() == "--") {
            return fallback
        }
        val clean = raw.trim()
        val num = clean.toDoubleOrNull() ?: return clean
        return try {
            val bd = BigDecimal.valueOf(num).setScale(maxDigits, RoundingMode.HALF_UP)
            val pattern = if (maxDigits <= 0) "#" else "#." + "#".repeat(maxDigits)
            val df = DecimalFormat(pattern).apply {
                roundingMode = RoundingMode.HALF_UP
            }
            df.format(bd)
        } catch (_: Exception) {
            clean
        }
    }
}

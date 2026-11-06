package com.gymshark.ui.home.profile.weight

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

object WeightValue {
    const val MIN = 350
    const val MAX = 2000
    const val DEFAULT = 700
    fun fromModel(weight: Float): Int = if (weight.isFinite()) (weight * 10).roundToInt().coerceIn(MIN, MAX) else DEFAULT
    fun parse(text: String): Int? {
        val normalized = text.trim().replace(',', '.')
        if (!Regex("[0-9]{1,3}(\\.[0-9])?").matches(normalized)) return null
        return runCatching { BigDecimal(normalized).movePointRight(1).setScale(0, RoundingMode.UNNECESSARY).intValueExact() }
            .getOrNull()?.takeIf { it in MIN..MAX }
    }
    fun format(tenths: Int, locale: Locale = Locale.getDefault()): String = NumberFormat.getNumberInstance(locale).apply {
        minimumFractionDigits = 1; maximumFractionDigits = 1; isGroupingUsed = false
    }.format(tenths / 10.0)
    fun step(value: Int, direction: Int) = (value + direction.coerceIn(-1, 1)).coerceIn(MIN, MAX)
}

object WeightHoldTiming {
    const val START_DELAY = 350L
    fun intervalMillis(elapsed: Long) = when {
        elapsed < 1500 -> 180L
        elapsed < 3500 -> 100L
        else -> 50L
    }
}

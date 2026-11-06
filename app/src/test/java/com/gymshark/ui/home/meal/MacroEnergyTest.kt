package com.gymshark.ui.home.meal

import org.junit.Assert.*
import org.junit.Test

class MacroEnergyTest {
    @Test fun distributionUsesMacroEnergyRatherThanRecordedCalories() {
        val energy = MacroEnergy.fromGrams(106.0, 52.0, 195.0)
        assertEquals(1672.0, energy.total, .0001)
        assertEquals(424.0 / 1672, energy.fractions[0].toDouble(), .00001)
        assertEquals(1f, energy.fractions.sum(), .00001f)
    }
    @Test fun emptyAndInvalidValuesNeverProduceNaN() {
        assertEquals(listOf(0f, 0f, 0f), MacroEnergy.fromGrams(0.0, 0.0, 0.0).fractions)
        assertEquals(listOf(0f, 0f, 1f), MacroEnergy.fromGrams(Double.NaN, -3.0, 1.0).fractions)
    }
}

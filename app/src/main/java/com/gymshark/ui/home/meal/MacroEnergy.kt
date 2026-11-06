package com.gymshark.ui.home.meal

/** Distribution of known macro energy; never substitutes the recorded calories. */
data class MacroEnergy(val protein: Double, val fat: Double, val carbs: Double) {
    val total: Double get() = protein + fat + carbs
    val fractions: List<Float> get() = listOf(protein, fat, carbs).map {
        if (total > 0.0) (it / total).toFloat() else 0f
    }
    companion object {
        fun fromGrams(protein: Double, fat: Double, carbs: Double): MacroEnergy {
            fun valid(value: Double) = if (value.isFinite() && value >= 0.0) value else 0.0
            return MacroEnergy(valid(protein) * 4, valid(fat) * 9, valid(carbs) * 4)
        }
    }
}

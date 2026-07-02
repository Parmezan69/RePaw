package com.gymshark.domain.models

enum class MuscleRegion(
    val storageName: String,
    val displayName: String,
    val exerciseCategoryName: String?
) {
    CHEST("\u0413\u0440\u0443\u0434\u0438", "Chest", "\u0413\u0440\u0443\u0434\u0438"),
    BACK("\u0421\u043F\u0438\u043D\u0430", "Back", "\u0421\u043F\u0438\u043D\u0430"),
    SHOULDERS("\u041F\u043B\u0435\u0447\u0456", "Shoulders", "\u041F\u043B\u0435\u0447\u0456"),
    BICEPS("\u0411\u0456\u0446\u0435\u043F\u0441", "Biceps", "\u0411\u0456\u0446\u0435\u043F\u0441"),
    TRICEPS("\u0422\u0440\u0456\u0446\u0435\u043F\u0441", "Triceps", "\u0422\u0440\u0456\u0446\u0435\u043F\u0441"),
    FOREARMS("Forearms", "Forearms", "\u0411\u0456\u0446\u0435\u043F\u0441"),
    ABS("Abs", "Abs", null),
    OBLIQUES("Obliques", "Obliques", null),
    GLUTES("Glutes", "Glutes", "\u041D\u043E\u0433\u0438"),
    QUADS("Quads", "Quads", "\u041D\u043E\u0433\u0438"),
    HAMSTRINGS("Hamstrings", "Hamstrings", "\u041D\u043E\u0433\u0438"),
    CALVES("Calves", "Calves", "\u041D\u043E\u0433\u0438");

    companion object {
        val storageNames: List<String> = entries.map { it.storageName }

        fun fromStorageName(value: String): MuscleRegion? =
            entries.firstOrNull { it.storageName == value || it.displayName == value }

        fun displayNameFor(value: String): String =
            fromStorageName(value)?.displayName ?: value

        fun isMapped(value: String): Boolean =
            fromStorageName(value) != null

        fun exerciseCategoriesFor(values: List<String>): List<String> =
            values.mapNotNull { value ->
                fromStorageName(value)?.exerciseCategoryName ?: value.takeIf { fromStorageName(it) == null }
            }.distinct()
    }
}

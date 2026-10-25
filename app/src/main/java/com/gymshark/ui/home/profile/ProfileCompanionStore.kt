package com.gymshark.ui.home.profile

import android.content.SharedPreferences
import java.time.LocalDate
import kotlin.random.Random

class ProfileCompanionStore(
    private val prefs: SharedPreferences,
    private val random: Random = Random.Default
) {
    fun currentHeroState(today: LocalDate = LocalDate.now()): ProfileHeroState =
        ProfileHeroState(
            companion = currentCompanion(),
            motivationText = currentMotivation(today)
        )

    fun assignedCompanion(): AnimalCompanion? =
        AnimalCompanionCatalog.byId(prefs.getString(KEY_ANIMAL_ID, null))

    fun debugSetCompanion(companionId: String, today: LocalDate = LocalDate.now()) {
        val companion = AnimalCompanionCatalog.byId(companionId) ?: return
        prefs.edit()
            .putString(KEY_ANIMAL_ID, companion.id)
            .putString(KEY_ANIMAL_ASSIGNED_DATE, today.toString())
            .apply()
    }

    private fun currentCompanion(): AnimalCompanion {
        val saved = assignedCompanion()
        if (saved != null) return saved

        val selected = pickWeighted(AnimalCompanionCatalog.animals)
        prefs.edit()
            .putString(KEY_ANIMAL_ID, selected.id)
            .putString(KEY_ANIMAL_ASSIGNED_DATE, LocalDate.now().toString())
            .apply()
        return selected
    }

    private fun currentMotivation(today: LocalDate): String {
        val todayText = today.toString()
        val savedDate = prefs.getString(KEY_MOTIVATION_DATE, null)
        val savedText = prefs.getString(KEY_MOTIVATION_TEXT, null)
        if (savedDate == todayText && !savedText.isNullOrBlank()) return savedText

        val next = MOTIVATIONS.random(random)
        prefs.edit()
            .putString(KEY_MOTIVATION_DATE, todayText)
            .putString(KEY_MOTIVATION_TEXT, next)
            .apply()
        return next
    }

    private fun pickWeighted(items: List<AnimalCompanion>): AnimalCompanion {
        val total = items.sumOf { it.chanceWeight }.coerceAtLeast(1)
        var ticket = random.nextInt(total)
        items.forEach { item ->
            ticket -= item.chanceWeight
            if (ticket < 0) return item
        }
        return AnimalCompanionCatalog.default
    }

    private companion object {
        const val KEY_ANIMAL_ID = "profile_companion_animal_id"
        const val KEY_ANIMAL_ASSIGNED_DATE = "profile_companion_assigned_date"
        const val KEY_MOTIVATION_DATE = "profile_motivation_date"
        const val KEY_MOTIVATION_TEXT = "profile_motivation_text"

        val MOTIVATIONS = listOf(
            "One clean rep.",
            "Stay consistent.",
            "Small steps count.",
            "Build momentum.",
            "Show up today.",
            "Progress compounds.",
            "Control the basics.",
            "Train smart."
        )
    }
}

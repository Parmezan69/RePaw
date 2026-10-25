package com.gymshark.ui.home.profile

import androidx.annotation.DrawableRes
import com.gymshark.R

data class AnimalCompanion(
    val id: String,
    val displayName: String,
    @DrawableRes val drawableRes: Int,
    val chanceWeight: Int
)

object AnimalCompanionCatalog {
    val animals = listOf(
        AnimalCompanion("cat", "Cat", R.drawable.profile_companion_cat, 25),
        AnimalCompanion("fox", "Fox", R.drawable.profile_companion_fox, 20),
        AnimalCompanion("rabbit", "Rabbit", R.drawable.profile_companion_rabbit, 18),
        AnimalCompanion("owl", "Owl", R.drawable.profile_companion_owl, 14),
        AnimalCompanion("wolf", "Wolf", R.drawable.profile_companion_wolf, 10),
        AnimalCompanion("panda", "Panda", R.drawable.profile_companion_panda, 7),
        AnimalCompanion("bear", "Bear", R.drawable.profile_companion_bear, 4),
        AnimalCompanion("tiger", "Tiger", R.drawable.profile_companion_tiger, 2)
    )

    val default: AnimalCompanion = animals.first()

    fun byId(id: String?): AnimalCompanion? =
        animals.firstOrNull { it.id == id }
}

package com.gymshark.ui.home.profile

data class ProfileHeroState(
    val companion: AnimalCompanion = AnimalCompanionCatalog.default,
    val motivationText: String = "Stay consistent."
)

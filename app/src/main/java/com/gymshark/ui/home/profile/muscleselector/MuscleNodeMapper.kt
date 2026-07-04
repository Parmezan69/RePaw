package com.gymshark.ui.home.profile.muscleselector

import com.gymshark.domain.models.MuscleRegion

object MuscleNodeMapper {
    private val nodeToRegion = mapOf(
        "muscle_chest_left" to MuscleRegion.CHEST,
        "muscle_chest_right" to MuscleRegion.CHEST,
        "muscle_back_upper" to MuscleRegion.BACK,
        "muscle_lats_left" to MuscleRegion.BACK,
        "muscle_lats_right" to MuscleRegion.BACK,
        "muscle_shoulders_left" to MuscleRegion.SHOULDERS,
        "muscle_shoulders_right" to MuscleRegion.SHOULDERS,
        "muscle_biceps_left" to MuscleRegion.BICEPS,
        "muscle_biceps_right" to MuscleRegion.BICEPS,
        "muscle_triceps_left" to MuscleRegion.TRICEPS,
        "muscle_triceps_right" to MuscleRegion.TRICEPS,
        "muscle_forearms_left" to MuscleRegion.FOREARMS,
        "muscle_forearms_right" to MuscleRegion.FOREARMS,
        "muscle_abs" to MuscleRegion.ABS,
        "muscle_obliques_left" to MuscleRegion.OBLIQUES,
        "muscle_obliques_right" to MuscleRegion.OBLIQUES,
        "muscle_glutes_left" to MuscleRegion.GLUTES,
        "muscle_glutes_right" to MuscleRegion.GLUTES,
        "muscle_quads_left" to MuscleRegion.QUADS,
        "muscle_quads_right" to MuscleRegion.QUADS,
        "muscle_hamstrings_left" to MuscleRegion.HAMSTRINGS,
        "muscle_hamstrings_right" to MuscleRegion.HAMSTRINGS,
        "muscle_calves_left" to MuscleRegion.CALVES,
        "muscle_calves_right" to MuscleRegion.CALVES
    )

    fun regionForNode(nodeName: String): MuscleRegion? = nodeToRegion[nodeName]
}

package com.gymshark.utils.theme

import android.graphics.Bitmap

object ThemeTransitionStore {
    var pending: PendingThemeTransition? = null
    var revealRunning: Boolean = false

    val isTransitionActive: Boolean
        get() = pending != null || revealRunning

    data class PendingThemeTransition(
        val snapshot: Bitmap,
        val centerX: Float,
        val centerY: Float,
        val scrollY: Int
    )
}

package com.gymshark.ui.home.profile

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import androidx.core.content.ContextCompat
import com.gymshark.R
import com.gymshark.domain.models.MuscleRegion

/** Decorative body map; the parent native button provides the accessible action. */
class MuscleFocusView @JvmOverloads constructor(context: Context, private val region: MuscleRegion? = null) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val unit = minOf(width / 72f, height / 112f)
        canvas.save()
        canvas.translate((width - 72 * unit) / 2, (height - 112 * unit) / 2)
        canvas.scale(unit, unit)
        val base = ContextCompat.getColor(context, R.color.repaw_outline)
        val accent = ContextCompat.getColor(context, R.color.repaw_primary)
        fun part(l: Float, t: Float, r: Float, b: Float, vararg regions: MuscleRegion) {
            paint.color = if (region in regions) accent else base
            canvas.drawRoundRect(l, t, r, b, 5f, 5f, paint)
        }
        paint.color = base
        canvas.drawCircle(36f, 10f, 8f, paint)
        part(19f, 24f, 53f, 47f, MuscleRegion.CHEST, MuscleRegion.BACK)
        part(12f, 24f, 21f, 37f, MuscleRegion.SHOULDERS)
        part(51f, 24f, 60f, 37f, MuscleRegion.SHOULDERS)
        part(10f, 39f, 19f, 58f, MuscleRegion.BICEPS, MuscleRegion.TRICEPS)
        part(53f, 39f, 62f, 58f, MuscleRegion.BICEPS, MuscleRegion.TRICEPS)
        part(8f, 60f, 17f, 78f, MuscleRegion.FOREARMS)
        part(55f, 60f, 64f, 78f, MuscleRegion.FOREARMS)
        part(25f, 49f, 47f, 65f, MuscleRegion.ABS, MuscleRegion.OBLIQUES)
        part(22f, 67f, 50f, 77f, MuscleRegion.GLUTES)
        part(22f, 79f, 34f, 94f, MuscleRegion.QUADS, MuscleRegion.HAMSTRINGS)
        part(38f, 79f, 50f, 94f, MuscleRegion.QUADS, MuscleRegion.HAMSTRINGS)
        part(22f, 96f, 33f, 111f, MuscleRegion.CALVES)
        part(39f, 96f, 50f, 111f, MuscleRegion.CALVES)
        canvas.restore()
    }
}

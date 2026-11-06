package com.gymshark.ui.home.meal

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.gymshark.R
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

class MacroDonutView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val oval = RectF()
    private val colors = intArrayOf(R.color.repaw_success, R.color.repaw_warning, R.color.chartBlue)
    private var values = listOf(0f, 0f, 0f)
    private var reveal = 1f
    private var animation: ValueAnimator? = null
    private var selected = -1
    var onSegmentSelected: ((Int) -> Unit)? = null
    private val density get() = resources.displayMetrics.density
    init { isClickable = true; importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    fun setEnergy(energy: MacroEnergy) {
        val next = energy.fractions
        if (next == values) return
        values = next
        animation?.cancel()
        if (ValueAnimator.areAnimatorsEnabled() && isLaidOut) {
            animation = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 320
                addUpdateListener { reveal = it.animatedValue as Float; invalidate() }
                start()
            }
        } else { reveal = 1f; invalidate() }
    }

    fun select(index: Int) { selected = index; invalidate() }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val stroke = 19 * density
        val radius = min(width, height) / 2f - 16 * density - stroke / 2
        if (radius <= 0) return
        val cx = width / 2f; val cy = height / 2f
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius)
        paint.strokeWidth = stroke
        paint.color = ContextCompat.getColor(context, R.color.repaw_surface_soft)
        canvas.drawOval(oval, paint)
        var start = -90f
        values.forEachIndexed { index, fraction ->
            val sweep = fraction * 360f
            if (sweep > 0) {
                paint.color = ContextCompat.getColor(context, colors[index])
                paint.strokeWidth = stroke + if (index == selected) 5 * density else 0f
                // A proportional gap never suppresses a tiny non-zero segment.
                val gap = min(3f, sweep * .12f)
                canvas.drawArc(oval, start + gap / 2, (sweep - gap) * reveal, false, paint)
            }
            start += sweep
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) return true
        if (event.actionMasked == MotionEvent.ACTION_UP) {
            val x = event.x - width / 2f; val y = event.y - height / 2f
            val radius = min(width, height) / 2f - 25.5f * density
            if (kotlin.math.abs(hypot(x, y) - radius) < 30 * density) {
                val angle = ((Math.toDegrees(atan2(y, x).toDouble()) + 450) % 360).toFloat()
                var end = 0f
                val index = values.indexOfFirst { end += it * 360; angle < end }
                if (index >= 0) { select(index); onSegmentSelected?.invoke(index) }
            }
            performClick()
            return true
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean { super.performClick(); return true }
    override fun onDetachedFromWindow() { animation?.cancel(); animation = null; super.onDetachedFromWindow() }
}

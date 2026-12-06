package com.gymshark.ui.home.pulse

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.gymshark.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min

/** Decorative heartbeat artwork. Its animation never represents a measured BPM. */
class PulseHeartView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val heart = Path().apply {
        moveTo(0f, 53f)
        cubicTo(-8f, 46f, -58f, 15f, -58f, -18f)
        cubicTo(-58f, -49f, -21f, -61f, 0f, -32f)
        cubicTo(21f, -61f, 58f, -49f, 58f, -18f)
        cubicTo(58f, 15f, 8f, 46f, 0f, 53f)
        close()
    }
    private val highlight = Path().apply { moveTo(-43f, -17f); cubicTo(-43f, -37f, -25f, -40f, -15f, -29f) }
    private val ringBounds = RectF(-92f, -92f, 92f, 92f)
    private val heartLight = color(R.color.pulse_heart_light)
    private val heartColor = color(R.color.pulse_heart)
    private val heartDeep = color(R.color.pulse_heart_deep)
    private val auraColor = color(R.color.pulse_heart_aura)
    private val ringColor = color(R.color.pulse_heart_ring)
    private val fill = LinearGradient(-38f, -46f, 45f, 52f,
        intArrayOf(heartLight, heartColor, heartDeep), floatArrayOf(0f, .48f, 1f), Shader.TileMode.CLAMP)
    private val aura = RadialGradient(0f, 0f, 104f,
        intArrayOf(auraColor, ColorUtils.setAlphaComponent(auraColor, 0)), null, Shader.TileMode.CLAMP)
    private var phase = 0f
    private var animator: ValueAnimator? = null
    private var motionEnabled = false
    private var measuring = false

    fun setMotionEnabled(enabled: Boolean) { motionEnabled = enabled; updateAnimation() }
    fun setMeasuring(value: Boolean) {
        if (measuring == value) return
        measuring = value
        animator?.cancel()
        animator = null
        updateAnimation()
    }

    private fun updateAnimation() {
        val shouldAnimate = motionEnabled && isAttachedToWindow && isShown && ValueAnimator.areAnimatorsEnabled()
        if (!shouldAnimate) {
            animator?.cancel()
            animator = null
            phase = 0f
            invalidate()
        } else if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = if (measuring) 1100L else 2400L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { phase = it.animatedValue as Float; invalidate() }
                start()
            }
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); updateAnimation() }
    override fun onDetachedFromWindow() { animator?.cancel(); animator = null; super.onDetachedFromWindow() }
    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (isAttachedToWindow) updateAnimation()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val unit = min(width - paddingLeft - paddingRight, height - paddingTop - paddingBottom) / 224f
        canvas.save()
        canvas.translate(width / 2f, height / 2f)
        canvas.scale(unit, unit)
        paint.style = Paint.Style.FILL
        paint.shader = aura
        paint.alpha = 255
        canvas.drawCircle(0f, 0f, 108f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = .8f
        paint.color = ringColor
        canvas.drawCircle(0f, 0f, 73f, paint)
        canvas.drawCircle(0f, 0f, 92f, paint)
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 2.2f
        paint.color = heartColor
        canvas.drawArc(ringBounds, -125f + phase * (if (measuring) 360f else 20f), 38f, false, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(-65f, 65f, 3f, paint)
        paint.color = ringColor
        canvas.drawCircle(65f, -65f, 2.5f, paint)

        val beat = if (measuring) {
            .085f * exp(-((phase - .17f) / .075f).let { it * it }) +
                .045f * exp(-((phase - .36f) / .075f).let { it * it })
        } else .025f * (1f - cos(phase * 2f * PI).toFloat())
        canvas.save()
        canvas.scale(1f + beat, 1f + beat)
        canvas.rotate(-7f)
        paint.color = ColorUtils.setAlphaComponent(heartDeep, 24)
        canvas.save()
        canvas.translate(0f, 7f)
        canvas.drawPath(heart, paint)
        canvas.restore()
        paint.shader = fill
        paint.alpha = 255
        canvas.drawPath(heart, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 4.5f
        paint.color = ColorUtils.setAlphaComponent(Color.WHITE, 110)
        canvas.drawPath(highlight, paint)
        canvas.restore()
        canvas.restore()
    }

    private fun color(id: Int) = ContextCompat.getColor(context, id)
}

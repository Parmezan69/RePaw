package com.gymshark.ui.home.profile.weight

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.gymshark.R

/** Drawn signature pressure pads; the number and controls remain native XML Views. */
class WeightScalePlatformView @JvmOverloads constructor(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var compression = 0f
    private var animator: ValueAnimator? = null
    private val d get() = resources.displayMetrics.density
    private fun color(id: Int) = ContextCompat.getColor(context,id)
    init { isClickable = true; isFocusable = true }
    override fun setPressed(pressed: Boolean) {
        super.setPressed(pressed)
        animator?.cancel()
        val target = if (pressed) 1f else 0f
        if (ValueAnimator.areAnimatorsEnabled() && isAttachedToWindow) {
            animator = ValueAnimator.ofFloat(compression,target).apply {
                duration = if (pressed) 110 else 180
                addUpdateListener { compression = it.animatedValue as Float; invalidate() }
                start()
            }
        } else { compression = target; invalidate() }
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.save()
        canvas.translate(0f, compression * 2.5f * d)
        val metal = ColorUtils.blendARGB(color(R.color.repaw_outline), color(R.color.repaw_surface_soft), .35f)
        for (i in 0..3) {
            val left = width * if (i % 2 == 0) .035f else .685f
            val right = width * if (i % 2 == 0) .315f else .965f
            val top = height * if (i < 2) .08f else .56f
            val bottom = height * if (i < 2) .43f else .91f
            paint.color = color(R.color.repaw_outline)
            canvas.drawRoundRect(left, top + 2*d, right, bottom + 2*d, 11*d, 11*d, paint)
            paint.color = metal
            canvas.drawRoundRect(left, top, right, bottom, 11*d, 11*d, paint)
            // Fine etched lines suggest brushed metal without a bitmap texture.
            paint.color = color(R.color.repaw_text_secondary)
            paint.alpha = 24
            paint.strokeWidth = .5f*d
            for (line in 1..12) {
                val y = top + (bottom-top) * line / 13f
                canvas.drawLine(left+7*d,y,right-7*d,y,paint)
            }
            paint.alpha = 255
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = d
            paint.color = color(if (isPressed) R.color.repaw_primary else R.color.repaw_outline)
            canvas.drawRoundRect(left,top,right,bottom,11*d,11*d,paint)
            paint.style = Paint.Style.FILL
        }
        val cx = width/2f
        val cy = height*.5f
        paint.color = color(R.color.repaw_primary)
        paint.alpha = (10 + compression*24).toInt()
        canvas.drawCircle(cx,cy,29*d,paint)
        paint.alpha = 255
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f*d
        canvas.drawCircle(cx,cy,14*d,paint)
        canvas.drawLine(cx-5*d,cy,cx+5*d,cy,paint)
        canvas.drawLine(cx,cy-5*d,cx,cy+5*d,paint)
        paint.style = Paint.Style.FILL
        canvas.restore()
    }
    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info); info.className = android.widget.Button::class.java.name
    }
    override fun performClick(): Boolean { super.performClick(); return true }
    override fun onDetachedFromWindow() { animator?.cancel(); animator = null; super.onDetachedFromWindow() }
}

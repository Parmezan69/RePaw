package com.gymshark.utils.theme

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateDecelerateInterpolator
import kotlin.math.hypot

class ThemeRevealOverlayView(
    context: Context,
    private val oldSnapshot: Bitmap,
    private val centerX: Float,
    private val centerY: Float
) : View(context) {

    private val revealPath = Path()
    private var radius = 0f

    init {
        setLayerType(LAYER_TYPE_SOFTWARE, null)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        revealPath.reset()
        revealPath.addCircle(centerX, centerY, radius, Path.Direction.CW)
        canvas.save()
        canvas.clipOutPath(revealPath)
        canvas.drawBitmap(oldSnapshot, 0f, 0f, null)
        canvas.restore()
    }

    fun start(onEnd: () -> Unit) {
        val overlayWidth = if (width > 0) width else oldSnapshot.width
        val overlayHeight = if (height > 0) height else oldSnapshot.height
        val endRadius = hypot(
            maxOf(centerX, overlayWidth - centerX),
            maxOf(centerY, overlayHeight - centerY)
        )
        ValueAnimator.ofFloat(0f, endRadius).apply {
            duration = 500L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                radius = it.animatedValue as Float
                invalidate()
            }
            doOnEndCompat {
                (parent as? ViewGroup)?.removeView(this@ThemeRevealOverlayView)
                if (!oldSnapshot.isRecycled) oldSnapshot.recycle()
                onEnd()
            }
            start()
        }
    }

    private fun ValueAnimator.doOnEndCompat(block: () -> Unit) {
        addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) = block()
        })
    }
}

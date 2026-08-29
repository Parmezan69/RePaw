package com.gymshark.utils.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.gymshark.R

class WaveView(context: Context, attrs: AttributeSet? = null) : View(context, attrs) {

    companion object {
        private const val ONBOARDING_BASELINE_RATIO = 0.48f
    }

    private data class SeaLayer(
        val amplitudeDp: Float,
        val segmentWidthRatio: Float,
        val baselineOffsetDp: Float,
        val phaseShift: Float,
        val alpha: Int,
        val colorRes: Int
    )

    private val path = Path()
    private val wavePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val seaLayers = listOf(
        SeaLayer(
            amplitudeDp = 18f,
            segmentWidthRatio = 0.92f,
            baselineOffsetDp = 30f,
            phaseShift = 0.18f,
            alpha = 120,
            colorRes = R.color.surfaceElevated
        ),
        SeaLayer(
            amplitudeDp = 34f,
            segmentWidthRatio = 0.78f,
            baselineOffsetDp = 0f,
            phaseShift = 0.34f,
            alpha = 235,
            colorRes = R.color.trainingActionSurface
        ),
        SeaLayer(
            amplitudeDp = 13f,
            segmentWidthRatio = 0.58f,
            baselineOffsetDp = 42f,
            phaseShift = 0.52f,
            alpha = 62,
            colorRes = R.color.trainingAction
        )
    )

    private var onboardingProgress = 0f

    var baseLine = 300f
        set(value) {
            field = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return

        val fixedBaseLine = height * ONBOARDING_BASELINE_RATIO
        seaLayers.forEach { layer ->
            drawSeaLayer(canvas, layer, fixedBaseLine)
        }
    }

    fun setOnboardingProgress(progress: Float) {
        onboardingProgress = progress.coerceIn(0f, 2f)
        baseLine = (height.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels) *
            ONBOARDING_BASELINE_RATIO
        invalidate()
    }

    private fun drawSeaLayer(canvas: Canvas, layer: SeaLayer, fixedBaseLine: Float) {
        val amplitude = layer.amplitudeDp.dp
        val segmentWidth = (width * layer.segmentWidthRatio).coerceAtLeast(180f.dp)
        val layerBaseLine = fixedBaseLine + layer.baselineOffsetDp.dp
        val phaseOffset = onboardingProgress * segmentWidth * layer.phaseShift
        var x = -segmentWidth * 2f - phaseOffset % segmentWidth

        path.reset()
        path.moveTo(x, layerBaseLine)

        while (x < width + segmentWidth * 2f) {
            path.cubicTo(
                x + segmentWidth * 0.18f,
                layerBaseLine - amplitude,
                x + segmentWidth * 0.32f,
                layerBaseLine - amplitude,
                x + segmentWidth * 0.50f,
                layerBaseLine
            )
            path.cubicTo(
                x + segmentWidth * 0.68f,
                layerBaseLine + amplitude,
                x + segmentWidth * 0.82f,
                layerBaseLine + amplitude,
                x + segmentWidth,
                layerBaseLine
            )
            x += segmentWidth
        }

        path.lineTo(width.toFloat(), height.toFloat())
        path.lineTo(0f, height.toFloat())
        path.close()

        wavePaint.color = colorWithAlpha(layer.colorRes, layer.alpha)
        canvas.drawPath(path, wavePaint)
    }

    private fun colorWithAlpha(colorRes: Int, alpha: Int): Int {
        val color = ContextCompat.getColor(context, colorRes)
        return (alpha.coerceIn(0, 255) shl 24) or (color and 0x00FFFFFF)
    }

    private val Float.dp: Float
        get() = this * resources.displayMetrics.density
}

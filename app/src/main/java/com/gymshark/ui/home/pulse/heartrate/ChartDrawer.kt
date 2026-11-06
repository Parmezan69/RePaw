package com.gymshark.ui.home.pulse.heartrate

import android.graphics.Paint
import android.graphics.Path
import android.view.TextureView
import androidx.core.content.ContextCompat
import com.gymshark.R
import java.util.concurrent.CopyOnWriteArrayList

internal class ChartDrawer(private val chartTextureView: TextureView) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * chartTextureView.resources.displayMetrics.density
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    fun draw(data: CopyOnWriteArrayList<Measurement<Float>>) {
        if (!chartTextureView.isAvailable) return
        val canvas = try { chartTextureView.lockCanvas() } catch (_: IllegalStateException) { null } ?: return
        try {
            canvas.drawColor(ContextCompat.getColor(chartTextureView.context, R.color.repaw_surface_soft))
            paint.color = ContextCompat.getColor(chartTextureView.context, R.color.repaw_primary)
            val values = SignalPlot.normalize(data.map { it.measurement })
            if (values.isEmpty()) return
            val w = canvas.width.toFloat(); val h = canvas.height.toFloat()
            if (values.size == 1) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(w / 2, h * values[0], paint.strokeWidth, paint)
                paint.style = Paint.Style.STROKE
            } else {
                val path = Path()
                values.forEachIndexed { i, value ->
                    val x = w * i / values.lastIndex
                    if (i == 0) path.moveTo(x, h * value) else path.lineTo(x, h * value)
                }
                canvas.drawPath(path, paint)
            }
        } finally {
            // Texture availability may change while the Fragment leaves the screen.
            runCatching { chartTextureView.unlockCanvasAndPost(canvas) }
        }
    }
}

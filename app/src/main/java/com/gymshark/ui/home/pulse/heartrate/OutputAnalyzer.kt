package com.gymshark.ui.home.pulse.heartrate

import android.content.Context
import android.os.CountDownTimer
import android.os.Handler
import android.view.TextureView
import com.gymshark.ui.home.pulse.PulseFragment

/** Samples and draws sequentially, so stopping cannot leave sampling threads behind. */
internal class OutputAnalyzer(
    @Suppress("UNUSED_PARAMETER") context: Context,
    graphTextureView: TextureView,
    private val mainHandler: Handler
) {
    private val chartDrawer = ChartDrawer(graphTextureView)
    private var timer: CountDownTimer? = null
    private var active = false

    fun measurePulse(textureView: TextureView, cameraService: CameraService) {
        stop()
        active = true
        val store = MeasureStore()
        val valleys = mutableListOf<Long>()
        val readings = ArrayDeque<Int>()
        val measurementLength = 15_000L
        val clipLength = 3_500L
        timer = object : CountDownTimer(measurementLength, 45L) {
            override fun onTick(remaining: Long) {
                if (!active) return
                send(PulseFragment.MESSAGE_PROGRESS, ((measurementLength - remaining) * 100 / measurementLength).toInt())
                // Let the camera exposure settle before detecting valleys.
                if (measurementLength - remaining < clipLength || !textureView.isAvailable) return
                // A small sample keeps bitmap copies bounded on the UI thread.
                val bitmap = runCatching { textureView.getBitmap(32, 32) }.getOrNull() ?: return
                val pixels = IntArray(bitmap.width * bitmap.height)
                bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                bitmap.recycle()
                val red = pixels.sumOf { (it shr 16) and 0xff }
                store.add(red)
                readings.addLast(red)
                if (readings.size > 14) readings.removeFirst()
                // Preserve the original 13-sample local-minimum detector (excluding the newest sample).
                if (readings.size == 14) {
                    val window = readings.take(13)
                    val middle = 7
                    if (window.all { it >= window[middle] } && window[middle] != window[middle - 1]) {
                        valleys += System.currentTimeMillis()
                        if (valleys.size >= 2) send(PulseFragment.MESSAGE_UPDATE_REALTIME, estimate(valleys))
                    }
                }
                chartDrawer.draw(store.getstdValues)
            }

            override fun onFinish() {
                if (!active) return
                active = false
                cameraService.stop()
                send(PulseFragment.MESSAGE_PROGRESS, 100)
                if (valleys.size < 2) send(PulseFragment.MESSAGE_CAMERA_NOT_AVAILABLE, null)
                else send(PulseFragment.MESSAGE_UPDATE_FINAL, estimate(valleys))
            }
        }.start()
    }

    private fun estimate(valleys: List<Long>): Float =
        60_000f * (valleys.size - 1) / (valleys.last() - valleys.first()).coerceAtLeast(1L)

    fun stop() { active = false; timer?.cancel(); timer = null }
    private fun send(what: Int, value: Any?) {
        mainHandler.obtainMessage(what, value).sendToTarget()
    }
}

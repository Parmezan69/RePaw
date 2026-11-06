package com.gymshark.ui.home.pulse.heartrate

/** Renderer coordinates only. No BPM detection or measurement filtering. */
internal object SignalPlot {
    fun normalize(samples: List<Float>): List<Float> {
        val finite = samples.filter { it.isFinite() }
        if (finite.isEmpty()) return emptyList()
        val low = finite.min(); val high = finite.max()
        if (high == low) return finite.map { .5f }
        val span = high.toDouble() - low.toDouble()
        return finite.map { (.1 + .8 * (it.toDouble() - low) / span).toFloat() }
    }
}

package com.gymshark.ui.home.pulse.heartrate

import org.junit.Assert.*
import org.junit.Test

class SignalPlotTest {
    @Test fun emptySignalHasNoPoints() { assertTrue(SignalPlot.normalize(emptyList()).isEmpty()) }
    @Test fun constantAndSingleSignalsStayAtCenter() {
        assertEquals(listOf(.5f), SignalPlot.normalize(listOf(73f)))
        assertEquals(listOf(.5f,.5f,.5f), SignalPlot.normalize(listOf(-2f,-2f,-2f)))
    }
    @Test fun invalidSamplesNeverProduceInvalidCoordinates() {
        assertEquals(listOf(.5f), SignalPlot.normalize(listOf(Float.NaN, 1f, Float.POSITIVE_INFINITY)))
    }
    @Test fun manySyntheticPointsStayInsidePlot() {
        val values = SignalPlot.normalize(List(1000) { kotlin.math.sin(it / 12.0).toFloat() })
        assertEquals(1000, values.size)
        assertTrue(values.all { it in .099f.. .901f })
    }
}

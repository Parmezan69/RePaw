package com.gymshark.ui.home.profile.weight

import org.junit.Assert.*
import org.junit.Test
import java.util.Locale

class WeightValueTest {
    @Test fun commaAndPointPreserveTenths() { assertEquals(817,WeightValue.parse("81,7")); assertEquals(817,WeightValue.parse("81.7")) }
    @Test fun boundsAndInvalidPrecisionAreRejected() {
        assertEquals(350,WeightValue.parse("35.0")); assertEquals(2000,WeightValue.parse("200"))
        listOf("34.9","200.1","81.75","NaN","81x","-81","1e2","").forEach { assertNull(it,WeightValue.parse(it)) }
    }
    @Test fun repeatedStepsHaveNoFloatingPointDrift() {
        var value = 815; repeat(150) { value = WeightValue.step(value,1) }
        assertEquals(965,value); repeat(150) { value = WeightValue.step(value,-1) }; assertEquals(815,value)
        assertEquals(350,WeightValue.step(350,-1)); assertEquals(2000,WeightValue.step(2000,1))
    }
    @Test fun displayAlwaysHasOneDecimal() { assertEquals("81.7",WeightValue.format(817,Locale.US)) }
    @Test fun accelerationIsBoundedAndMonotonic() {
        assertEquals(180L,WeightHoldTiming.intervalMillis(350)); assertEquals(100L,WeightHoldTiming.intervalMillis(1500))
        assertEquals(50L,WeightHoldTiming.intervalMillis(3500)); assertEquals(50L,WeightHoldTiming.intervalMillis(100000))
    }
}

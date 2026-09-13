package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class FormActiveFillClockTest {

    @Test
    fun interactionAccumulatesUntilIdleCap() {
        val clock = FormActiveFillClock(idlePauseMs = 10_000L)
        clock.onInteraction(0L)
        assertEquals(4_000L, clock.snapshot(4_000L))
        clock.onInteraction(4_000L)
        assertEquals(4_000L, clock.snapshot(4_000L))
        clock.onInteraction(20_000L)
        assertEquals(14_000L, clock.snapshot(20_000L))
    }

    @Test
    fun pauseStopsUntilTheNextInteraction() {
        val clock = FormActiveFillClock(idlePauseMs = 10_000L)
        clock.onInteraction(0L)
        clock.pause(3_000L)
        assertEquals(3_000L, clock.snapshot(8_000L))
        clock.onInteraction(9_000L)
        assertEquals(3_000L, clock.snapshot(9_000L))
        assertEquals(5_000L, clock.snapshot(11_000L))
    }

    @Test
    fun restoreKeepsPriorAccumulatedTime() {
        val clock = FormActiveFillClock(idlePauseMs = 10_000L)
        clock.restore(1_500L)
        assertEquals(1_500L, clock.snapshot(10_000L))
        clock.onInteraction(10_000L)
        assertEquals(3_500L, clock.snapshot(12_000L))
    }

    @Test
    fun activeFillSecFloorsMilliseconds() {
        assertEquals(2, FormTelemetry.activeFillSec(2_999L))
        assertEquals(0, FormTelemetry.activeFillSec(0L))
        assertEquals(null, FormTelemetry.activeFillSec(null))
    }
}

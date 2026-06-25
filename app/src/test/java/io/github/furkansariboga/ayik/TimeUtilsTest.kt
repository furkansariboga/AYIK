/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import io.github.furkansariboga.ayik.util.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class TimeUtilsTest {

    private fun fmt(millis: Long) = TimeUtils.formatElapsed(millis, "d", "h", "m", "s")

    @Test
    fun zero_showsOnlySeconds() {
        assertEquals("0s", fmt(0))
    }

    @Test
    fun secondsOnly() {
        assertEquals("45s", fmt(TimeUnit.SECONDS.toMillis(45)))
    }

    @Test
    fun fullBreakdown() {
        val millis = TimeUnit.DAYS.toMillis(1) + TimeUnit.HOURS.toMillis(2) +
            TimeUnit.MINUTES.toMillis(3) + TimeUnit.SECONDS.toMillis(4)
        assertEquals("1d 2h 3m 4s", fmt(millis))
    }

    @Test
    fun showsLowerUnitsOnceHigherIsPresent() {
        // exactly 1 hour -> hours, minutes(0), seconds(0) shown
        assertEquals("1h 0m 0s", fmt(TimeUnit.HOURS.toMillis(1)))
    }

    @Test
    fun negativeClampedToZero() {
        assertEquals("0s", fmt(-5000))
    }
}

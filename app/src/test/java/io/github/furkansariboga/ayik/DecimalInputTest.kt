/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import io.github.furkansariboga.ayik.util.DecimalInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DecimalInputTest {
    @Test
    fun commaAndPointMeanTheSame() {
        assertEquals(5.5, DecimalInput.parseDecimal("5,50")!!, 0.0001)
        assertEquals(5.5, DecimalInput.parseDecimal("5.50")!!, 0.0001)
    }

    @Test
    fun nativeDigitsAreRead() {
        assertEquals(12.5, DecimalInput.parseDecimal("١٢٫٥")!!, 0.0001)
        assertEquals(30, DecimalInput.parseInteger("३०"))
    }

    @Test
    fun rejectsOtherText() {
        assertTrue(DecimalInput.isValidDecimal(""))
        assertTrue(DecimalInput.isValidDecimal("5,"))
        assertFalse(DecimalInput.isValidDecimal("1.234,5"))
        assertFalse(DecimalInput.isValidDecimal("-5"))
        assertFalse(DecimalInput.isValidInteger("5,5"))
    }

    @Test
    fun separatorAloneIsNotANumber() = assertEquals(null, DecimalInput.parseDecimal(","))
}

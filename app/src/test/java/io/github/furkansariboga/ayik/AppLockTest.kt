/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import io.github.furkansariboga.ayik.security.CredentialHasher
import io.github.furkansariboga.ayik.security.LockoutPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockTest {
    @Test
    fun hashIsSaltedAndVerifies() {
        val stored = CredentialHasher.hash("1234")
        assertNotEquals(stored, CredentialHasher.hash("1234"))
        assertTrue(CredentialHasher.verify("1234", stored))
        assertFalse(CredentialHasher.verify("1235", stored))
        assertFalse(CredentialHasher.isLegacy(stored))
    }

    @Test
    fun oldHashStillUnlocks() {
        val sha256Of1234 = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4"
        assertTrue(CredentialHasher.isLegacy(sha256Of1234))
        assertTrue(CredentialHasher.verify("1234", sha256Of1234))
        assertFalse(CredentialHasher.verify("0000", sha256Of1234))
    }

    @Test
    fun lockoutGrowsAndIsCapped() {
        assertEquals(0L, LockoutPolicy.durationAfter(4))
        assertEquals(30_000L, LockoutPolicy.durationAfter(5))
        assertEquals(60_000L, LockoutPolicy.durationAfter(6))
        assertEquals(300_000L, LockoutPolicy.durationAfter(50))
    }

    @Test
    fun lockoutCountsTimeSinceBoot() {
        assertEquals(20_000L, LockoutPolicy.remaining(30_000, 100_000, 1, 110_000, 1))
        assertEquals(0L, LockoutPolicy.remaining(30_000, 100_000, 1, 130_000, 1))
        // After a restart the wait starts again.
        assertEquals(25_000L, LockoutPolicy.remaining(30_000, 100_000, 1, 5_000, 2))
    }
}

/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.security

/**
 * Wait time after wrong PIN/password entries. It uses the time since boot, because the user can
 * change the wall clock. After a restart the full wait starts again.
 */
object LockoutPolicy {
    private const val MAX_ATTEMPTS_BEFORE_LOCKOUT = 5
    private const val LOCKOUT_BASE_MS = 30_000L     // 30s after the 5th failure
    private const val MAX_LOCKOUT_MS = 300_000L     // capped at 5 minutes

    fun durationAfter(failedAttempts: Int): Long {
        if (failedAttempts < MAX_ATTEMPTS_BEFORE_LOCKOUT) return 0L
        val shift = (failedAttempts - MAX_ATTEMPTS_BEFORE_LOCKOUT).coerceAtMost(20)
        return (LOCKOUT_BASE_MS shl shift).coerceAtMost(MAX_LOCKOUT_MS)
    }

    fun remaining(duration: Long, startedAt: Long, startedBoot: Int, now: Long, currentBoot: Int): Long {
        val waited = if (startedBoot == currentBoot && now >= startedAt) now - startedAt else now
        return (duration - waited).coerceAtLeast(0L)
    }
}

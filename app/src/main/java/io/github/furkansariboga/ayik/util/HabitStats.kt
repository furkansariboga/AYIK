/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import java.util.concurrent.TimeUnit

/**
 * Pure, Context-free derived calculations extracted from the UI (4.2) so they can be unit
 * tested (7.1) and are not recomputed inline on every recomposition.
 */
object HabitStats {

    /** Whole days between creation and now, never negative. */
    fun cleanDays(nowMillis: Long, createdTimestamp: Long): Long =
        TimeUnit.MILLISECONDS.toDays(nowMillis - createdTimestamp).coerceAtLeast(0)

    /** Total money attributed to abstaining since creation. */
    fun totalSavings(dailyCost: Double, days: Long): Double = dailyCost * days

    /** Total minutes reclaimed since creation. */
    fun reclaimedMinutes(dailyTimeMinutes: Int, days: Long): Long = dailyTimeMinutes.toLong() * days

    /**
     * Mean interval (ms) between consecutive relapse timestamps. Returns 0 when fewer than
     * two timestamps are supplied. Order-independent (sorts descending internally).
     */
    fun averageRelapseIntervalMillis(timestamps: List<Long>): Long {
        if (timestamps.size < 2) return 0L
        val sortedDesc = timestamps.sortedDescending()
        var total = 0L
        for (i in 0 until sortedDesc.size - 1) {
            total += sortedDesc[i] - sortedDesc[i + 1]
        }
        return total / (sortedDesc.size - 1)
    }

    /** The streak starts at the latest relapse, but never before the tracker's start date. */
    fun streakStart(createdTimestamp: Long, relapseTimestamps: List<Long>): Long =
        maxOf(createdTimestamp, relapseTimestamps.maxOrNull() ?: createdTimestamp)
}

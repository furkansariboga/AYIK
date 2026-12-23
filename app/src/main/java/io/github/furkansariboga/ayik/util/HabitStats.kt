/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import io.github.furkansariboga.ayik.domain.model.Milestone
import java.util.concurrent.TimeUnit

/**
 * Pure, Context-free derived calculations extracted from the UI (4.2) so they can be unit
 * tested (7.1) and are not recomputed inline on every recomposition.
 */
object HabitStats {

    /** Whole days between [startTimestamp] and [endMillis], never negative. */
    fun cleanDays(endMillis: Long, startTimestamp: Long): Long =
        TimeUnit.MILLISECONDS.toDays(endMillis - startTimestamp).coerceAtLeast(0)

    /** Money attributed to abstaining for [days] days. */
    fun savings(dailyCost: Double, days: Long): Double = dailyCost * days

    /** Minutes reclaimed in [days] days. */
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

    /** A streak that ended with a relapse at [end]. */
    data class Streak(val start: Long, val end: Long) {
        val days: Long get() = cleanDays(end, start)
    }

    /** Every finished streak between the tracker's start and the current streak, newest first. */
    fun pastStreaks(createdTimestamp: Long, currentStart: Long, relapseTimestamps: List<Long>): List<Streak> {
        val ends = (relapseTimestamps + currentStart)
            .filter { it > createdTimestamp && it <= currentStart }.distinct().sorted()
        return (listOf(createdTimestamp) + ends).zipWithNext { start, end -> Streak(start, end) }.reversed()
    }

    /**
     * Milestones that older versions awarded by counting across relapses. No streak contains
     * them, so they are listed separately. Ones that the start date rules out are left out.
     */
    fun milestonesAcrossRelapses(
        milestones: List<Milestone>, createdTimestamp: Long, firstStreakDays: Long
    ): List<Milestone> = milestones.filter {
        it.streakStart == 0L && it.dayThreshold > firstStreakDays &&
            cleanDays(it.achievedTimestamp, createdTimestamp) >= it.dayThreshold
    }
}

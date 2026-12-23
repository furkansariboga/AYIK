/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import io.github.furkansariboga.ayik.domain.model.Milestone
import io.github.furkansariboga.ayik.util.HabitStats
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.concurrent.TimeUnit

class HabitStatsTest {

    @Test
    fun cleanDays_countsWholeDays() {
        val created = 0L
        val now = TimeUnit.DAYS.toMillis(10) + TimeUnit.HOURS.toMillis(5)
        assertEquals(10L, HabitStats.cleanDays(now, created))
    }

    @Test
    fun cleanDays_neverNegative() {
        val created = TimeUnit.DAYS.toMillis(5)
        assertEquals(0L, HabitStats.cleanDays(0L, created))
    }

    @Test
    fun savings_multiplies() {
        assertEquals(50.0, HabitStats.savings(5.0, 10), 0.0001)
    }

    @Test
    fun reclaimedMinutes_multiplies() {
        assertEquals(300L, HabitStats.reclaimedMinutes(30, 10))
    }

    @Test
    fun averageInterval_lessThanTwo_isZero() {
        assertEquals(0L, HabitStats.averageRelapseIntervalMillis(emptyList()))
        assertEquals(0L, HabitStats.averageRelapseIntervalMillis(listOf(1000L)))
    }

    @Test
    fun averageInterval_evenSpacing() {
        // timestamps 0, 10, 20 -> two 10-gaps -> average 10
        assertEquals(10L, HabitStats.averageRelapseIntervalMillis(listOf(0L, 10L, 20L)))
    }

    @Test
    fun averageInterval_orderIndependent() {
        assertEquals(
            HabitStats.averageRelapseIntervalMillis(listOf(0L, 10L, 20L)),
            HabitStats.averageRelapseIntervalMillis(listOf(20L, 0L, 10L))
        )
    }

    @Test
    fun streakStart_isLatestRelapse_butNotBeforeStartDate() {
        assertEquals(100L, HabitStats.streakStart(100L, emptyList()))
        assertEquals(300L, HabitStats.streakStart(100L, listOf(300L, 200L)))
        assertEquals(500L, HabitStats.streakStart(500L, listOf(300L)))
    }

    @Test
    fun pastStreaks_splitAtRelapses_newestFirst() {
        assertEquals(emptyList<HabitStats.Streak>(), HabitStats.pastStreaks(100L, 100L, emptyList()))
        assertEquals(
            listOf(HabitStats.Streak(200L, 300L), HabitStats.Streak(100L, 200L)),
            HabitStats.pastStreaks(100L, 300L, listOf(300L, 200L, 50L))
        )
    }

    @Test
    fun milestonesAcrossRelapses_keepsOnlyWhatNoStreakContains() {
        val day = 24 * 60 * 60 * 1000L
        fun milestone(days: Int, at: Long, streakStart: Long = 0) =
            Milestone(habitId = 1, dayThreshold = days, label = "", achievedTimestamp = at, streakStart = streakStart)
        val kept = milestone(7, 7 * day)
        val all = listOf(milestone(5, 5 * day), kept, milestone(8, 3 * day), milestone(9, 14 * day, streakStart = 5 * day))
        assertEquals(listOf(kept), HabitStats.milestonesAcrossRelapses(all, 0L, firstStreakDays = 5))
    }
}

/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import io.github.furkansariboga.ayik.util.MilestoneUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestoneUtilsTest {

    @Test
    fun specs_baseLadderDayValues() {
        val days = MilestoneUtils.milestoneSpecs(0).map { it.days }
        val expected = (1..14).toList() +
            listOf(21, 28, 35, 42, 49, 56) +
            listOf(90, 120, 150, 180, 210, 240, 270, 300, 330, 365)
        assertEquals(expected, days)
    }

    @Test
    fun specs_areSortedAscending() {
        val days = MilestoneUtils.milestoneSpecs(1000).map { it.days }
        assertEquals(days.sorted(), days)
    }

    @Test
    fun specs_extendYearlyOneYearAhead() {
        // upToDays 365 -> includes year 2 (730) but not year 3 (1095)
        val days = MilestoneUtils.milestoneSpecs(365).map { it.days }
        assertTrue(days.contains(730))
        assertTrue(!days.contains(1095))
    }

    @Test
    fun emoji_specialDays() {
        val byDay = MilestoneUtils.milestoneSpecs(0).associate { it.days to it.emoji }
        assertEquals("🌱", byDay[1])
        assertEquals("🔥", byDay[7])
        assertEquals("💪", byDay[14])
        assertEquals("👑", byDay[365]) // 1 year
    }

    @Test
    fun achievedThresholds_includesOnlyReached() {
        assertEquals(listOf(1, 2, 3, 4, 5, 6, 7), MilestoneUtils.achievedThresholds(7))
        assertTrue(MilestoneUtils.achievedThresholds(0).isEmpty())
    }

    @Test
    fun nextThreshold_progression() {
        assertEquals(1, MilestoneUtils.nextThresholdDays(0))
        assertEquals(8, MilestoneUtils.nextThresholdDays(7))
        assertEquals(21, MilestoneUtils.nextThresholdDays(14))
        assertEquals(730, MilestoneUtils.nextThresholdDays(365))
    }

    @Test
    fun nextThreshold_labelKindMatchesSevenAndYear() {
        val specs = MilestoneUtils.milestoneSpecs(0)
        assertEquals(MilestoneUtils.LabelKind.ONE_WEEK, specs.first { it.days == 7 }.kind)
        assertEquals(MilestoneUtils.LabelKind.ONE_YEAR, specs.first { it.days == 365 }.kind)
    }
}

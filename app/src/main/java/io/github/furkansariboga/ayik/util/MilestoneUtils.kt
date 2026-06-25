/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/
package io.github.furkansariboga.ayik.util

import android.content.Context
import io.github.furkansariboga.ayik.R

/**
 * Dynamic milestone generation:
 * - Days 1–14: every day
 * - Weeks 3–8 (days 21–56): every week
 * - Months 3–12 (days 90–365): every month (~30 days)
 * - Years 2+: every year (365 days) — extends dynamically
 *
 * The day/emoji ladder is produced by [milestoneSpecs], a pure (Context-free) function so it
 * can be unit tested (4.2 / 7.1). Localized labels are applied separately in
 * [generateMilestones].
 */
object MilestoneUtils {

    data class MilestoneDefinition(
        val days: Int,
        val label: String,
        val emoji: String
    )

    enum class LabelKind { ONE_DAY, ONE_WEEK, ONE_YEAR, DAYS, WEEKS, MONTHS, YEARS }

    /** A milestone before localization: its day threshold, emoji and how to label it. */
    data class MilestoneSpec(val days: Int, val emoji: String, val kind: LabelKind, val arg: Int)

    /**
     * Pure ladder of milestone specs up to (and one year past) [upToDays]. No Android types,
     * so it is directly unit-testable.
     */
    fun milestoneSpecs(upToDays: Int): List<MilestoneSpec> {
        val specs = mutableListOf<MilestoneSpec>()

        // Days 1–14: every day
        for (d in 1..14) {
            val emoji = when (d) { 1 -> "🌱"; 7 -> "🔥"; 14 -> "💪"; else -> "⭐" }
            val kind = when (d) { 1 -> LabelKind.ONE_DAY; 7 -> LabelKind.ONE_WEEK; else -> LabelKind.DAYS }
            specs.add(MilestoneSpec(d, emoji, kind, d))
        }

        // Weeks 3–8 (days 21, 28, 35, 42, 49, 56)
        for (w in 3..8) {
            val emoji = when (w) { 4 -> "🏅"; 8 -> "🎯"; else -> "🌟" }
            specs.add(MilestoneSpec(w * 7, emoji, LabelKind.WEEKS, w))
        }

        // Months 3–12 (approx 90, 120, 150, 180, 210, 240, 270, 300, 330, 365)
        for (m in 3..12) {
            val d = if (m == 12) 365 else m * 30
            val emoji = when (m) { 3 -> "🥉"; 6 -> "🥈"; 12 -> "👑"; else -> "🏆" }
            val kind = if (m == 12) LabelKind.ONE_YEAR else LabelKind.MONTHS
            specs.add(MilestoneSpec(d, emoji, kind, m))
        }

        // Years 2+: dynamically extend (one year ahead)
        var year = 2
        while (year * 365 <= upToDays + 365) {
            val emoji = when {
                year == 2 -> "💎"; year == 5 -> "🌈"; year == 10 -> "🏰"; year % 5 == 0 -> "✨"; else -> "👑"
            }
            specs.add(MilestoneSpec(year * 365, emoji, LabelKind.YEARS, year))
            year++
        }

        return specs.filter { it.days <= upToDays + 365 }
    }

    private fun labelFor(context: Context, spec: MilestoneSpec): String = when (spec.kind) {
        LabelKind.ONE_DAY -> context.getString(R.string.milestone_one_day)
        LabelKind.ONE_WEEK -> context.getString(R.string.milestone_one_week)
        LabelKind.ONE_YEAR -> context.getString(R.string.milestone_one_year)
        LabelKind.DAYS -> context.getString(R.string.milestone_days, spec.arg)
        LabelKind.WEEKS -> context.getString(R.string.milestone_weeks, spec.arg)
        LabelKind.MONTHS -> context.getString(R.string.milestone_months, spec.arg)
        LabelKind.YEARS -> context.getString(R.string.milestone_years, spec.arg)
    }

    /**
     * Generate all milestone definitions up to and including the given number of days, with
     * localized labels. Dynamic — produces yearly milestones for however long the user has
     * been clean.
     */
    fun generateMilestones(context: Context, upToDays: Int): List<MilestoneDefinition> =
        milestoneSpecs(upToDays).map { MilestoneDefinition(it.days, labelFor(context, it), it.emoji) }

    /** Day thresholds that should be awarded for [cleanDays] (pure, unit-testable). */
    fun achievedThresholds(cleanDays: Int): List<Int> =
        milestoneSpecs(cleanDays).filter { it.days <= cleanDays }.map { it.days }

    /** The next upcoming day threshold after [cleanDays], or null (pure, unit-testable). */
    fun nextThresholdDays(cleanDays: Int): Int? =
        milestoneSpecs(cleanDays + 365).firstOrNull { it.days > cleanDays }?.days

    /** Get milestones that should be awarded for a given number of clean days. */
    fun getAchievedMilestones(context: Context, cleanDays: Int): List<MilestoneDefinition> =
        generateMilestones(context, cleanDays).filter { it.days <= cleanDays }

    /** Get the next upcoming milestone for a given number of clean days. */
    fun getNextMilestone(context: Context, cleanDays: Int): MilestoneDefinition? =
        generateMilestones(context, cleanDays + 365).firstOrNull { it.days > cleanDays }
}

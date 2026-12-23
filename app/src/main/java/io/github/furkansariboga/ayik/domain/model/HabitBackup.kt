/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.domain.model

/**
 * One tracker with its whole history, as read from a backup file. The [Habit.id] and all
 * habitId values are placeholders; real ids are assigned when the backup is imported.
 */
data class HabitBackup(
    val habit: Habit,
    val relapses: List<Relapse> = emptyList(),
    val restTokens: List<RestToken> = emptyList(),
    val milestones: List<Milestone> = emptyList(),
    val urges: List<Urge> = emptyList()
)

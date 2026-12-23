/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.domain.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A craving the user logged. It never affects the streak. */
@Entity(
    tableName = "urges",
    foreignKeys = [ForeignKey(
        entity = Habit::class,
        parentColumns = ["id"],
        childColumns = ["habitId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["habitId"])]
)
data class Urge(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val habitId: Int,
    val timestamp: Long = System.currentTimeMillis(),
    val intensity: Int = DEFAULT_INTENSITY, // 1 (mild) to 5 (very strong)
    val trigger: String = "",
    val outcome: String = OUTCOME_OPEN
) {
    companion object {
        const val MIN_INTENSITY = 1
        const val MAX_INTENSITY = 5
        const val DEFAULT_INTENSITY = 3

        const val OUTCOME_OPEN = "" // the user left before answering
        const val OUTCOME_PASSED = "PASSED"
        const val OUTCOME_RELAPSED = "RELAPSED"
    }
}

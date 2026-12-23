/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Milestone
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.HabitBackup
import io.github.furkansariboga.ayik.domain.model.RestToken
import io.github.furkansariboga.ayik.domain.model.Urge
import io.github.furkansariboga.ayik.domain.repository.HabitRepository
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

/**
 * Serializes the entire local dataset to / from JSON so users can back up and restore their
 * trackers (1.1). Uses org.json (bundled with Android) to avoid adding a dependency. The data
 * never leaves the device unless the user explicitly exports a file.
 */
object BackupManager {

    const val FORMAT_VERSION = 1

    suspend fun export(repository: HabitRepository): String {
        val habitsArray = JSONArray()
        for (habit in repository.getAllHabitsSync()) {
            val relapses = repository.getRelapsesForHabitSync(habit.id)
            val restTokens = repository.getRestTokensForHabit(habit.id).first()
            val milestones = repository.getMilestonesForHabit(habit.id).first()
            val urges = repository.getUrgesForHabit(habit.id).first()

            val habitJson = JSONObject().apply {
                put("name", habit.name)
                put("lastOccurrenceTimestamp", habit.lastOccurrenceTimestamp)
                put("dailyCost", habit.dailyCost)
                put("createdTimestamp", habit.createdTimestamp)
                put("dailyTimeMinutes", habit.dailyTimeMinutes)
                put("relapses", JSONArray().apply {
                    relapses.forEach { r ->
                        put(JSONObject().apply {
                            put("timestamp", r.timestamp)
                            put("journalNote", r.journalNote)
                            put("trigger", r.trigger)
                            put("hourOfDay", r.hourOfDay)
                            put("dayOfWeek", r.dayOfWeek)
                        })
                    }
                })
                put("restTokens", JSONArray().apply {
                    restTokens.forEach { t ->
                        put(JSONObject().apply {
                            put("timestamp", t.timestamp)
                            put("type", t.type)
                            put("note", t.note)
                        })
                    }
                })
                put("urges", JSONArray().apply {
                    urges.forEach { u ->
                        put(JSONObject().apply {
                            put("timestamp", u.timestamp)
                            put("intensity", u.intensity)
                            put("trigger", u.trigger)
                            put("outcome", u.outcome)
                        })
                    }
                })
                put("milestones", JSONArray().apply {
                    milestones.forEach { m ->
                        put(JSONObject().apply {
                            put("dayThreshold", m.dayThreshold)
                            put("label", m.label)
                            put("emoji", m.emoji)
                            put("achievedTimestamp", m.achievedTimestamp)
                            put("streakStart", m.streakStart)
                        })
                    }
                })
            }
            habitsArray.put(habitJson)
        }

        return JSONObject().apply {
            put("app", "AYIK")
            put("formatVersion", FORMAT_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("habits", habitsArray)
        }.toString(2)
    }

    /** Adds the backup in [json] to the existing data. Nothing is written if the file is invalid. */
    suspend fun import(repository: HabitRepository, json: String) = repository.importBackup(parse(json))

    fun parse(json: String): List<HabitBackup> {
        val root = JSONObject(json)
        require(root.optString("app") == "AYIK") { "Not an AYIK backup file" }
        require(root.optInt("formatVersion", 1) <= FORMAT_VERSION) { "Backup is from a newer version" }
        return root.getJSONArray("habits").mapObjects { h ->
            val created = h.getLong("createdTimestamp")
            HabitBackup(
                habit = Habit(
                    name = h.getString("name"),
                    lastOccurrenceTimestamp = h.optLong("lastOccurrenceTimestamp", created),
                    dailyCost = h.optDouble("dailyCost", 0.0),
                    createdTimestamp = created,
                    dailyTimeMinutes = h.optInt("dailyTimeMinutes", 0)
                ),
                relapses = h.optJSONArray("relapses").mapObjects { r ->
                    Relapse(
                        habitId = 0,
                        timestamp = r.getLong("timestamp"),
                        journalNote = r.optString("journalNote", ""),
                        trigger = r.optString("trigger", ""),
                        hourOfDay = r.optInt("hourOfDay", -1),
                        dayOfWeek = r.optInt("dayOfWeek", -1)
                    )
                },
                restTokens = h.optJSONArray("restTokens").mapObjects { t ->
                    RestToken(
                        habitId = 0,
                        timestamp = t.getLong("timestamp"),
                        type = t.optString("type", RestToken.TYPE_DIFFICULT),
                        note = t.optString("note", "")
                    )
                },
                milestones = h.optJSONArray("milestones").mapObjects { m ->
                    Milestone(
                        habitId = 0,
                        dayThreshold = m.getInt("dayThreshold"),
                        label = m.optString("label", ""),
                        emoji = m.optString("emoji", "⭐"),
                        achievedTimestamp = m.optLong("achievedTimestamp", System.currentTimeMillis()),
                        streakStart = m.optLong("streakStart", 0)
                    )
                },
                urges = h.optJSONArray("urges").mapObjects { u ->
                    Urge(
                        habitId = 0,
                        timestamp = u.getLong("timestamp"),
                        intensity = u.optInt("intensity", Urge.DEFAULT_INTENSITY)
                            .coerceIn(Urge.MIN_INTENSITY, Urge.MAX_INTENSITY),
                        trigger = u.optString("trigger", ""),
                        outcome = u.optString("outcome", Urge.OUTCOME_OPEN)
                    )
                }
            )
        }
    }

    private fun <T> JSONArray?.mapObjects(transform: (JSONObject) -> T): List<T> =
        if (this == null) emptyList() else (0 until length()).map { transform(getJSONObject(it)) }
}

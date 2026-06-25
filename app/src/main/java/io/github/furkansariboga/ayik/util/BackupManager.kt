/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Milestone
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.RestToken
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
                put("milestones", JSONArray().apply {
                    milestones.forEach { m ->
                        put(JSONObject().apply {
                            put("dayThreshold", m.dayThreshold)
                            put("label", m.label)
                            put("emoji", m.emoji)
                            put("achievedTimestamp", m.achievedTimestamp)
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

    /** Restores trackers from [json], adding them to the existing data. Throws on bad input. */
    suspend fun import(repository: HabitRepository, json: String) {
        val root = JSONObject(json)
        require(root.optString("app") == "AYIK") { "Not an AYIK backup file" }
        val habits = root.getJSONArray("habits")
        for (i in 0 until habits.length()) {
            val h = habits.getJSONObject(i)
            val created = h.getLong("createdTimestamp")
            val newId = repository.insertHabitReturningId(
                Habit(
                    name = h.getString("name"),
                    lastOccurrenceTimestamp = h.optLong("lastOccurrenceTimestamp", created),
                    dailyCost = h.optDouble("dailyCost", 0.0),
                    createdTimestamp = created,
                    dailyTimeMinutes = h.optInt("dailyTimeMinutes", 0)
                )
            ).toInt()

            h.optJSONArray("relapses")?.let { arr ->
                for (j in 0 until arr.length()) {
                    val r = arr.getJSONObject(j)
                    repository.insertRelapse(
                        Relapse(
                            habitId = newId,
                            timestamp = r.getLong("timestamp"),
                            journalNote = r.optString("journalNote", ""),
                            trigger = r.optString("trigger", ""),
                            hourOfDay = r.optInt("hourOfDay", -1),
                            dayOfWeek = r.optInt("dayOfWeek", -1)
                        )
                    )
                }
            }
            h.optJSONArray("restTokens")?.let { arr ->
                for (j in 0 until arr.length()) {
                    val t = arr.getJSONObject(j)
                    repository.insertRestToken(
                        RestToken(
                            habitId = newId,
                            timestamp = t.getLong("timestamp"),
                            type = t.optString("type", RestToken.TYPE_DIFFICULT),
                            note = t.optString("note", "")
                        )
                    )
                }
            }
            h.optJSONArray("milestones")?.let { arr ->
                for (j in 0 until arr.length()) {
                    val m = arr.getJSONObject(j)
                    repository.insertMilestone(
                        Milestone(
                            habitId = newId,
                            dayThreshold = m.getInt("dayThreshold"),
                            label = m.optString("label", ""),
                            emoji = m.optString("emoji", "⭐"),
                            achievedTimestamp = m.optLong("achievedTimestamp", System.currentTimeMillis())
                        )
                    )
                }
            }
        }
    }
}

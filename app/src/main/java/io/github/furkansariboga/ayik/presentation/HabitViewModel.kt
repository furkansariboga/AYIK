/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.presentation

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Milestone
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.RestToken
import io.github.furkansariboga.ayik.domain.repository.HabitRepository
import android.content.ContentResolver
import android.net.Uri
import io.github.furkansariboga.ayik.util.BackupManager
import io.github.furkansariboga.ayik.util.MilestoneNotificationHelper
import io.github.furkansariboga.ayik.util.MilestoneUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltViewModel
class HabitViewModel @Inject constructor(
    private val repository: HabitRepository,
    private val application: Application
) : ViewModel() {

    val habits: StateFlow<List<Habit>> = repository.getAllHabits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addHabit(name: String, timestamp: Long, dailyCost: Double = 0.0, dailyTimeMinutes: Int = 0) {
        viewModelScope.launch {
            repository.insertHabit(
                Habit(
                    name = name,
                    lastOccurrenceTimestamp = timestamp,
                    dailyCost = dailyCost,
                    createdTimestamp = timestamp,
                    dailyTimeMinutes = dailyTimeMinutes
                )
            )
        }
    }

    fun updateHabit(habit: Habit) {
        viewModelScope.launch {
            repository.updateHabit(habit)
        }
    }

    fun deleteHabit(habit: Habit) {
        viewModelScope.launch {
            repository.deleteHabit(habit)
        }
    }

    // Holds enough state to undo the most recently recorded relapse (see undoLastRelapse).
    private data class UndoableRelapse(val relapseId: Int, val habitId: Int, val previousLastOccurrence: Long)
    private var lastUndoableRelapse: UndoableRelapse? = null

    /**
     * Record a relapse. [timestamp] defaults to now but may be a past time (1.3); the hour
     * and day-of-week are derived from it. The streak resets to the most recent occurrence,
     * so logging an older relapse never shortens the current streak.
     */
    fun addRelapse(
        habit: Habit,
        timestamp: Long = System.currentTimeMillis(),
        journalNote: String = "",
        trigger: String = ""
    ) {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val hourOfDay = cal.get(Calendar.HOUR_OF_DAY)
        val dayOfWeek = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4; Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6
            else -> 7 // Sunday
        }
        val previousLastOccurrence = habit.lastOccurrenceTimestamp
        val newLastOccurrence = maxOf(previousLastOccurrence, timestamp)
        viewModelScope.launch {
            val id = repository.insertRelapse(
                Relapse(
                    habitId = habit.id,
                    timestamp = timestamp,
                    journalNote = journalNote,
                    trigger = trigger,
                    hourOfDay = hourOfDay,
                    dayOfWeek = dayOfWeek
                )
            ).toInt()
            repository.updateHabit(habit.copy(lastOccurrenceTimestamp = newLastOccurrence))
            lastUndoableRelapse = UndoableRelapse(id, habit.id, previousLastOccurrence)
        }
    }

    /** Undo the relapse recorded by the last [addRelapse] call (1.2). */
    fun undoLastRelapse() {
        val undo = lastUndoableRelapse ?: return
        lastUndoableRelapse = null
        viewModelScope.launch {
            // @Delete matches on the primary key, so only the id needs to be correct.
            repository.deleteRelapse(Relapse(id = undo.relapseId, habitId = undo.habitId, timestamp = 0))
            repository.getHabitByIdSync(undo.habitId)?.let { habit ->
                repository.updateHabit(habit.copy(lastOccurrenceTimestamp = undo.previousLastOccurrence))
            }
        }
    }

    /** Delete a single relapse from history and recompute the streak start (1.4). */
    fun deleteRelapse(relapse: Relapse) {
        viewModelScope.launch {
            repository.deleteRelapse(relapse)
            repository.getHabitByIdSync(relapse.habitId)?.let { habit ->
                val remaining = repository.getRelapsesForHabitSync(relapse.habitId)
                val newLast = (remaining.maxOfOrNull { it.timestamp } ?: habit.createdTimestamp)
                    .coerceAtLeast(habit.createdTimestamp)
                repository.updateHabit(habit.copy(lastOccurrenceTimestamp = newLast))
            }
        }
    }

    fun addRestToken(
        habitId: Int,
        type: String,
        note: String = "",
        timestamp: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            repository.insertRestToken(
                RestToken(
                    habitId = habitId,
                    timestamp = timestamp,
                    type = type,
                    note = note
                )
            )
        }
    }

    /** Delete a single rest token from history (1.4). */
    fun deleteRestToken(restToken: RestToken) {
        viewModelScope.launch {
            repository.deleteRestToken(restToken)
        }
    }

    fun getRelapsesForHabit(habitId: Int): Flow<List<Relapse>> {
        return repository.getRelapsesForHabit(habitId)
    }

    fun getRestTokensForHabit(habitId: Int): Flow<List<RestToken>> {
        return repository.getRestTokensForHabit(habitId)
    }

    fun getMilestonesForHabit(habitId: Int): Flow<List<Milestone>> {
        return repository.getMilestonesForHabit(habitId)
    }

    fun getHabitById(id: Int): Flow<Habit?> {
        return repository.getHabitById(id)
    }

    /** Export all data as JSON to [uri] (1.1). [onResult] is invoked with success/failure. */
    fun exportData(resolver: ContentResolver, uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try {
                val json = BackupManager.export(repository)
                resolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } ?: error("no stream")
                true
            } catch (_: Exception) {
                false
            }
            onResult(ok)
        }
    }

    /** Import data from a JSON backup at [uri], merging into existing data (1.1). */
    fun importData(resolver: ContentResolver, uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try {
                val text = resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("no stream")
                BackupManager.import(repository, text)
                true
            } catch (_: Exception) {
                false
            }
            onResult(ok)
        }
    }

    // Guards against re-sweeping milestones (and its per-habit DB lookups) on every habit
    // list emission when the clean-day count hasn't changed (6.2).
    private val lastMilestoneCheckDays = mutableMapOf<Int, Int>()

    fun checkAndAwardMilestones(habit: Habit) {
        val now = System.currentTimeMillis()
        val cleanDays = TimeUnit.MILLISECONDS.toDays(now - habit.createdTimestamp).toInt()
        if (lastMilestoneCheckDays[habit.id] == cleanDays) return
        lastMilestoneCheckDays[habit.id] = cleanDays
        viewModelScope.launch {
            val achievedDefs = MilestoneUtils.getAchievedMilestones(application, cleanDays)

            for (def in achievedDefs) {
                val existing = repository.getMilestoneByThreshold(habit.id, def.days)
                if (existing == null) {
                    repository.insertMilestone(
                        Milestone(
                            habitId = habit.id,
                            dayThreshold = def.days,
                            label = def.label,
                            emoji = def.emoji,
                            achievedTimestamp = now
                        )
                    )
                    // Send notification
                    try {
                        MilestoneNotificationHelper.showMilestoneNotification(
                            context = application,
                            habitName = habit.name,
                            milestoneEmoji = def.emoji,
                            milestoneLabel = def.label,
                            notificationId = habit.id * 1000 + def.days
                        )
                    } catch (_: Exception) {
                        // Notification permission may not be granted
                    }
                }
            }
        }
    }
}

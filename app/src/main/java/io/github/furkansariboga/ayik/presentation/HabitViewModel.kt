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
import io.github.furkansariboga.ayik.domain.model.Urge
import io.github.furkansariboga.ayik.domain.repository.HabitRepository
import android.content.ContentResolver
import android.net.Uri
import io.github.furkansariboga.ayik.util.BackupManager
import io.github.furkansariboga.ayik.util.HabitStats
import io.github.furkansariboga.ayik.util.MilestoneAwarder
import io.github.furkansariboga.ayik.widget.WidgetUpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import javax.inject.Inject

@HiltViewModel
class HabitViewModel @Inject constructor(
    private val repository: HabitRepository,
    private val application: Application
) : ViewModel() {

    val habits: StateFlow<List<Habit>> = repository.getAllHabits()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addHabit(name: String, timestamp: Long, dailyCost: Double = 0.0, dailyTimeMinutes: Int = 0) {
        change {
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

    fun updateHabit(habit: Habit) = change {
        if (repository.getHabitByIdSync(habit.id)?.createdTimestamp != habit.createdTimestamp) {
            MilestoneAwarder.changeStreak(application, repository, habit.id) { repository.updateHabit(habit) }
        } else {
            repository.updateHabit(habit)
        }
    }

    fun deleteHabit(habit: Habit) = change { repository.deleteHabit(habit) }

    /** Runs a data change, then refreshes the widgets so they never show the old state. */
    private fun change(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            WidgetUpdateManager.forceUpdate(application)
        }
    }

    /**
     * Record a relapse. [timestamp] defaults to now but may be a past time (1.3); the hour
     * and day-of-week are derived from it. The streak resets to the most recent occurrence,
     * so logging an older relapse never shortens the current streak. [onRecorded] receives the
     * saved relapse, so that an undo removes exactly that one.
     */
    fun addRelapse(
        habitId: Int,
        timestamp: Long = System.currentTimeMillis(),
        journalNote: String = "",
        trigger: String = "",
        onRecorded: (Relapse) -> Unit = {}
    ) = change {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val dayOfWeek = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1; Calendar.TUESDAY -> 2; Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4; Calendar.FRIDAY -> 5; Calendar.SATURDAY -> 6
            else -> 7 // Sunday
        }
        val relapse = Relapse(
            habitId = habitId,
            timestamp = timestamp,
            journalNote = journalNote,
            trigger = trigger,
            hourOfDay = cal.get(Calendar.HOUR_OF_DAY),
            dayOfWeek = dayOfWeek
        )
        var id = 0
        MilestoneAwarder.changeStreak(application, repository, habitId) { id = repository.insertRelapse(relapse).toInt() }
        onRecorded(relapse.copy(id = id))
    }

    /** Delete a single relapse and recompute the streak start (1.4). Also used for undo. */
    fun deleteRelapse(relapse: Relapse) = change {
        MilestoneAwarder.changeStreak(application, repository, relapse.habitId) { repository.deleteRelapse(relapse) }
    }

    /** Log an urge. [onSaved] receives its id, for [setUrgeOutcome]. */
    fun addUrge(habitId: Int, intensity: Int, trigger: String, onSaved: (Int) -> Unit) {
        viewModelScope.launch {
            onSaved(repository.insertUrge(Urge(habitId = habitId, intensity = intensity, trigger = trigger)).toInt())
        }
    }

    fun setUrgeOutcome(urgeId: Int, outcome: String) {
        viewModelScope.launch { repository.updateUrgeOutcome(urgeId, outcome) }
    }

    fun deleteUrge(urge: Urge) {
        viewModelScope.launch { repository.deleteUrge(urge) }
    }

    fun getUrgesForHabit(habitId: Int): Flow<List<Urge>> = repository.getUrgesForHabit(habitId)

    fun addRestToken(
        habitId: Int,
        type: String,
        note: String = "",
        timestamp: Long = System.currentTimeMillis()
    ) = change {
        repository.insertRestToken(
            RestToken(
                habitId = habitId,
                timestamp = timestamp,
                type = type,
                note = note
            )
        )
    }

    /** Delete a single rest token from history (1.4). */
    fun deleteRestToken(restToken: RestToken) = change { repository.deleteRestToken(restToken) }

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
                withContext(Dispatchers.IO) {
                    resolver.openOutputStream(uri, "wt")?.use { it.write(json.toByteArray()) } ?: error("no stream")
                }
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
                val text = withContext(Dispatchers.IO) {
                    resolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("no stream")
                }
                BackupManager.import(repository, text)
                WidgetUpdateManager.forceUpdate(application)
                true
            } catch (_: Exception) {
                false
            }
            onResult(ok)
        }
    }

    // Guards against re-sweeping milestones (and its per-habit DB lookups) on every habit
    // list emission when neither the streak nor its day count has changed (6.2).
    private val lastMilestoneCheck = mutableMapOf<Int, Pair<Long, Long>>()

    fun checkAndAwardMilestones(habit: Habit) {
        val start = habit.lastOccurrenceTimestamp
        val state = start to HabitStats.cleanDays(System.currentTimeMillis(), start)
        if (lastMilestoneCheck[habit.id] == state) return
        lastMilestoneCheck[habit.id] = state
        viewModelScope.launch { MilestoneAwarder.check(application, repository, habit) }
    }
}

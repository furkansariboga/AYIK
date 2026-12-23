/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.widget

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.EntryPointAccessors
import io.github.furkansariboga.ayik.data.local.HabitDatabase
import io.github.furkansariboga.ayik.di.WidgetEntryPoint
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.RestToken
import kotlinx.coroutines.flow.first

val Context.widgetDataStore by preferencesDataStore(name = "widget_prefs")

object WidgetDataHelper {

    fun habitIdKey(appWidgetId: Int) = intPreferencesKey("widget_habit_$appWidgetId")
    val hideNameKey = booleanPreferencesKey("widget_hide_name")
    val updateIntervalKey = intPreferencesKey("widget_update_interval")

    suspend fun getHabitForWidget(context: Context, appWidgetId: Int): Habit? {
        val prefs = context.widgetDataStore.data.first()
        val habitId = prefs[habitIdKey(appWidgetId)] ?: return null
        val db = getDatabase(context)
        return db.habitDao.getHabitByIdSync(habitId)
    }

    suspend fun getUpdateIntervalMinutes(context: Context): Int {
        val prefs = context.widgetDataStore.data.first()
        return prefs[updateIntervalKey] ?: 30
    }

    suspend fun getAllHabits(context: Context): List<Habit> {
        val db = getDatabase(context)
        return db.habitDao.getAllHabitsSync()
    }

    suspend fun getRelapsesForHabit(context: Context, habitId: Int): List<Relapse> {
        val db = getDatabase(context)
        return db.habitDao.getRelapsesForHabit(habitId).first()
    }

    suspend fun getRestTokensForHabit(context: Context, habitId: Int): List<RestToken> {
        val db = getDatabase(context)
        return db.habitDao.getRestTokensForHabit(habitId).first()
    }

    // Shares the single Hilt-provided HabitDatabase instead of building a second Room
    // instance against the same file (1.5).
    fun getDatabase(context: Context): HabitDatabase {
        return EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetEntryPoint::class.java
        ).habitDatabase()
    }
}

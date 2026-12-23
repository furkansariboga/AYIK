/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.widget

import android.content.Context
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.RestToken
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Everything a heatmap widget shows. [habit] is null until the user picks a tracker. */
data class WidgetState(
    val habit: Habit? = null,
    val relapses: List<Relapse> = emptyList(),
    val restTokens: List<RestToken> = emptyList(),
    val hideName: Boolean = false,
    val now: Long = System.currentTimeMillis()
) {
    val elapsed: Long get() = if (habit == null) 0L else (now - habit.lastOccurrenceTimestamp).coerceAtLeast(0L)

    companion object {
        private val refreshes = MutableStateFlow(0)

        /** Redraws running sessions at once, for example in a new app language. */
        fun refresh() = refreshes.update { it + 1 }

        /**
         * Glance keeps a widget session alive for a while and does not run provideGlance again
         * during it. The widget must observe its data, or an update in that time shows old data.
         */
        @OptIn(ExperimentalCoroutinesApi::class)
        fun observe(context: Context, appWidgetId: Int): Flow<WidgetState> {
            val dao = WidgetDataHelper.getDatabase(context).habitDao
            val clock = refreshes.flatMapLatest {
                flow { while (true) { emit(System.currentTimeMillis()); delay(30_000L) } }
            }
            return context.widgetDataStore.data
                .map { it[WidgetDataHelper.habitIdKey(appWidgetId)] to (it[WidgetDataHelper.hideNameKey] ?: false) }
                .distinctUntilChanged()
                .flatMapLatest { (habitId, hideName) ->
                    if (habitId == null) flowOf(WidgetState())
                    else combine(
                        dao.getHabitById(habitId),
                        dao.getRelapsesForHabit(habitId),
                        dao.getRestTokensForHabit(habitId),
                        clock
                    ) { habit, relapses, restTokens, now ->
                        if (habit == null) WidgetState() else WidgetState(habit, relapses, restTokens, hideName, now)
                    }
                }
        }
    }
}

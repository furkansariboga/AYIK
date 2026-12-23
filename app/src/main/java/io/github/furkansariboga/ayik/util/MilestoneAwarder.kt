/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import android.content.Context
import androidx.core.content.ContextCompat
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Milestone
import io.github.furkansariboga.ayik.domain.repository.HabitRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/** Awards reached milestones. Used by the dashboard and by the background check. */
object MilestoneAwarder {

    private val NOTIFY_WINDOW_MS = TimeUnit.DAYS.toMillis(2)

    // The dashboard and the background check can run together; this prevents double awards.
    private val mutex = Mutex()

    suspend fun check(context: Context, repository: HabitRepository, habit: Habit) =
        mutex.withLock {
            // Read again: the start date may have changed while waiting.
            repository.getHabitByIdSync(habit.id)?.let { award(context, repository, it, notify = true) }
        }

    /**
     * Runs a [change] to the start date or the relapses, then recalculates the streak. What the
     * new streak has already reached is stored without notifications.
     */
    suspend fun changeStreak(context: Context, repository: HabitRepository, habitId: Int, change: suspend () -> Unit) =
        mutex.withLock {
            change()
            repository.recomputeStreakStart(habitId)
            repository.getHabitByIdSync(habitId)?.let { award(context, repository, it, notify = false) }
        }

    /** The milestones of the streak that began at [start], [days] days long, with their real dates. */
    fun milestonesOf(context: Context, habitId: Int, start: Long, days: Long): List<Milestone> =
        MilestoneUtils.getAchievedMilestones(context, days.toInt()).map {
            Milestone(
                habitId = habitId,
                dayThreshold = it.days,
                label = it.label,
                emoji = it.emoji,
                achievedTimestamp = start + TimeUnit.DAYS.toMillis(it.days.toLong()),
                streakStart = start
            )
        }

    private suspend fun award(appContext: Context, repository: HabitRepository, habit: Habit, notify: Boolean) {
        // Below Android 13 the app language does not reach the application context.
        val context = ContextCompat.getContextForLanguage(appContext)
        val now = System.currentTimeMillis()
        val start = habit.lastOccurrenceTimestamp
        val stored = repository.getMilestonesForHabit(habit.id).first()
        val added = milestonesOf(context, habit.id, start, HabitStats.cleanDays(now, start)).filter { new ->
            // An older version may already have announced it for this streak.
            stored.none {
                it.dayThreshold == new.dayThreshold &&
                    (it.streakStart == start || it.streakStart == 0L && it.achievedTimestamp >= new.achievedTimestamp)
            }
        }
        added.forEach { repository.insertMilestone(it) }
        // A tracker with an old start date reaches many milestones at once: announce only the
        // latest one, and only if it is recent.
        val latest = added.maxByOrNull { it.dayThreshold } ?: return
        if (notify && now - latest.achievedTimestamp <= NOTIFY_WINDOW_MS) {
            MilestoneNotificationHelper.showMilestoneNotification(
                context = context,
                habitName = habit.name,
                milestoneEmoji = latest.emoji,
                milestoneLabel = latest.label,
                notificationId = habit.id * 1000 + latest.dayThreshold
            )
        }
    }
}

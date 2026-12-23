/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import android.content.Context
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Milestone
import io.github.furkansariboga.ayik.domain.repository.HabitRepository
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

    /** Saves a new start date and rebuilds the milestones to match it, without notifications. */
    suspend fun changeStartDate(context: Context, repository: HabitRepository, updated: Habit) =
        mutex.withLock {
            repository.deleteMilestonesForHabit(updated.id)
            repository.updateHabit(updated)
            repository.recomputeStreakStart(updated.id)
            award(context, repository, updated, notify = false)
        }

    private suspend fun award(context: Context, repository: HabitRepository, habit: Habit, notify: Boolean) {
        val now = System.currentTimeMillis()
        val cleanDays = HabitStats.cleanDays(now, habit.createdTimestamp).toInt()
        val added = MilestoneUtils.getAchievedMilestones(context, cleanDays)
            .filter { repository.getMilestoneByThreshold(habit.id, it.days) == null }
        for (def in added) {
            repository.insertMilestone(
                Milestone(
                    habitId = habit.id,
                    dayThreshold = def.days,
                    label = def.label,
                    emoji = def.emoji,
                    achievedTimestamp = achievedAt(habit, def.days)
                )
            )
        }
        // A tracker with an old start date reaches many milestones at once: announce only the
        // latest one, and only if it is recent.
        val latest = added.maxByOrNull { it.days } ?: return
        if (notify && now - achievedAt(habit, latest.days) <= NOTIFY_WINDOW_MS) {
            MilestoneNotificationHelper.showMilestoneNotification(
                context = context,
                habitName = habit.name,
                milestoneEmoji = latest.emoji,
                milestoneLabel = latest.label,
                notificationId = habit.id * 1000 + latest.days
            )
        }
    }

    private fun achievedAt(habit: Habit, days: Int): Long =
        habit.createdTimestamp + TimeUnit.DAYS.toMillis(days.toLong())
}

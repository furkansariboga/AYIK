/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/
package io.github.furkansariboga.ayik.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Milestone
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.HabitBackup
import io.github.furkansariboga.ayik.domain.model.RestToken
import io.github.furkansariboga.ayik.domain.model.Urge
import io.github.furkansariboga.ayik.util.HabitStats
import kotlinx.coroutines.flow.Flow

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits ORDER BY lastOccurrenceTimestamp DESC")
    fun getAllHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits WHERE id = :id")
    fun getHabitById(id: Int): Flow<Habit?>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getHabitByIdSync(id: Int): Habit?

    @Query("SELECT * FROM habits")
    suspend fun getAllHabitsSync(): List<Habit>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabit(habit: Habit)

    @Insert
    suspend fun insertHabitReturningId(habit: Habit): Long

    @Update
    suspend fun updateHabit(habit: Habit)

    @Delete
    suspend fun deleteHabit(habit: Habit)

    // Relapse operations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRelapse(relapse: Relapse): Long

    @Delete
    suspend fun deleteRelapse(relapse: Relapse)

    @Query("SELECT * FROM relapses WHERE habitId = :habitId ORDER BY timestamp DESC")
    fun getRelapsesForHabit(habitId: Int): Flow<List<Relapse>>

    @Query("SELECT * FROM relapses WHERE habitId = :habitId ORDER BY timestamp DESC")
    suspend fun getRelapsesForHabitSync(habitId: Int): List<Relapse>

    @Query("SELECT * FROM relapses WHERE habitId = :habitId AND timestamp >= :sinceTimestamp ORDER BY timestamp DESC")
    fun getRelapsesForHabitSince(habitId: Int, sinceTimestamp: Long): Flow<List<Relapse>>

    @Query("DELETE FROM relapses WHERE habitId = :habitId")
    suspend fun deleteRelapsesForHabit(habitId: Int)

    // Rest Token operations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRestToken(restToken: RestToken): Long

    @Delete
    suspend fun deleteRestToken(restToken: RestToken)

    @Query("SELECT * FROM rest_tokens WHERE habitId = :habitId ORDER BY timestamp DESC")
    fun getRestTokensForHabit(habitId: Int): Flow<List<RestToken>>

    @Query("SELECT * FROM rest_tokens WHERE habitId = :habitId AND timestamp >= :start AND timestamp <= :end ORDER BY timestamp DESC")
    fun getRestTokensForHabitBetween(habitId: Int, start: Long, end: Long): Flow<List<RestToken>>

    @Query("DELETE FROM rest_tokens WHERE habitId = :habitId")
    suspend fun deleteRestTokensForHabit(habitId: Int)

    // Milestone operations
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestone(milestone: Milestone)

    @Query("SELECT * FROM milestones WHERE habitId = :habitId ORDER BY dayThreshold ASC")
    fun getMilestonesForHabit(habitId: Int): Flow<List<Milestone>>

    @Query("SELECT * FROM milestones WHERE habitId = :habitId AND dayThreshold = :dayThreshold LIMIT 1")
    suspend fun getMilestoneByThreshold(habitId: Int, dayThreshold: Int): Milestone?

    @Query("DELETE FROM milestones WHERE habitId = :habitId")
    suspend fun deleteMilestonesForHabit(habitId: Int)

    // Urge operations
    @Insert
    suspend fun insertUrge(urge: Urge): Long

    @Query("UPDATE urges SET outcome = :outcome WHERE id = :id")
    suspend fun updateUrgeOutcome(id: Int, outcome: String)

    @Delete
    suspend fun deleteUrge(urge: Urge)

    @Query("SELECT * FROM urges WHERE habitId = :habitId ORDER BY timestamp DESC")
    fun getUrgesForHabit(habitId: Int): Flow<List<Urge>>

    @Query("SELECT * FROM urges WHERE habitId = :habitId")
    suspend fun getUrgesForHabitSync(habitId: Int): List<Urge>

    @Query("SELECT * FROM rest_tokens WHERE habitId = :habitId")
    suspend fun getRestTokensForHabitSync(habitId: Int): List<RestToken>

    @Query("SELECT * FROM milestones WHERE habitId = :habitId")
    suspend fun getMilestonesForHabitSync(habitId: Int): List<Milestone>

    /** Sets the streak start from the tracker's start date and its remaining relapses. */
    @Transaction
    suspend fun recomputeStreakStart(habitId: Int) {
        val habit = getHabitByIdSync(habitId) ?: return
        val start = HabitStats.streakStart(habit.createdTimestamp, getRelapsesForHabitSync(habitId).map { it.timestamp })
        if (start != habit.lastOccurrenceTimestamp) updateHabit(habit.copy(lastOccurrenceTimestamp = start))
    }

    /**
     * Imports everything or nothing. A tracker that already exists (same name and start date)
     * only receives the entries it lacks, so importing the same file twice adds nothing.
     */
    @Transaction
    suspend fun importBackup(items: List<HabitBackup>) {
        for (item in items) {
            val existing = getAllHabitsSync().firstOrNull {
                it.name == item.habit.name && it.createdTimestamp == item.habit.createdTimestamp
            }
            val habitId = existing?.id ?: insertHabitReturningId(item.habit.copy(id = 0)).toInt()

            val relapses = getRelapsesForHabitSync(habitId).mapTo(mutableSetOf()) { it.timestamp }
            item.relapses.filter { relapses.add(it.timestamp) }
                .forEach { insertRelapse(it.copy(id = 0, habitId = habitId)) }

            val tokens = getRestTokensForHabitSync(habitId).mapTo(mutableSetOf()) { it.timestamp to it.type }
            item.restTokens.filter { tokens.add(it.timestamp to it.type) }
                .forEach { insertRestToken(it.copy(id = 0, habitId = habitId)) }

            val milestones = getMilestonesForHabitSync(habitId).mapTo(mutableSetOf()) { it.dayThreshold }
            item.milestones.filter { milestones.add(it.dayThreshold) }
                .forEach { insertMilestone(it.copy(id = 0, habitId = habitId)) }

            val urges = getUrgesForHabitSync(habitId).mapTo(mutableSetOf()) { it.timestamp }
            item.urges.filter { urges.add(it.timestamp) }
                .forEach { insertUrge(it.copy(id = 0, habitId = habitId)) }

            recomputeStreakStart(habitId)
        }
    }
}

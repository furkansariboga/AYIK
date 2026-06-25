/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.furkansariboga.ayik.data.local.HabitDao
import io.github.furkansariboga.ayik.data.local.HabitDatabase
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.RestToken
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HabitDaoTest {

    private lateinit var db: HabitDatabase
    private lateinit var dao: HabitDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, HabitDatabase::class.java).allowMainThreadQueries().build()
        dao = db.habitDao
    }

    @After
    fun tearDown() { db.close() }

    @Test
    fun insertAndDeleteRelapse() = runBlocking {
        val habitId = dao.insertHabitReturningId(Habit(name = "Test", lastOccurrenceTimestamp = 0L, createdTimestamp = 0L)).toInt()
        val relapseId = dao.insertRelapse(Relapse(habitId = habitId, timestamp = 1000L)).toInt()
        assertEquals(1, dao.getRelapsesForHabitSync(habitId).size)

        dao.deleteRelapse(Relapse(id = relapseId, habitId = habitId, timestamp = 0L))
        assertEquals(0, dao.getRelapsesForHabitSync(habitId).size)
    }

    @Test
    fun deletingHabitCascadesChildren() = runBlocking {
        val habit = Habit(name = "Cascade", lastOccurrenceTimestamp = 0L, createdTimestamp = 0L)
        val habitId = dao.insertHabitReturningId(habit).toInt()
        dao.insertRelapse(Relapse(habitId = habitId, timestamp = 1L))
        dao.insertRestToken(RestToken(habitId = habitId, timestamp = 1L, type = RestToken.TYPE_DIFFICULT))

        dao.deleteHabit(habit.copy(id = habitId))

        assertEquals(0, dao.getRelapsesForHabitSync(habitId).size)
        assertEquals(0, dao.getRestTokensForHabit(habitId).first().size)
    }
}

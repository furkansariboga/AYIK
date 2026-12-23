/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.furkansariboga.ayik.data.local.HabitDatabase
import io.github.furkansariboga.ayik.data.repository.HabitRepositoryImpl
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.Urge
import io.github.furkansariboga.ayik.util.BackupManager
import io.github.furkansariboga.ayik.util.MilestoneAwarder
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class BackupAndMilestoneTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private lateinit var db: HabitDatabase
    private lateinit var repository: HabitRepositoryImpl

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, HabitDatabase::class.java).build()
        repository = HabitRepositoryImpl(db.habitDao)
    }

    @After
    fun tearDown() = db.close()

    private suspend fun seed(): Int {
        val id = repository.insertHabitReturningId(Habit(name = "A", lastOccurrenceTimestamp = 2000L, createdTimestamp = 1000L)).toInt()
        repository.insertRelapse(Relapse(habitId = id, timestamp = 2000L, journalNote = "n"))
        repository.insertUrge(Urge(habitId = id, timestamp = 1500L, intensity = 4, outcome = Urge.OUTCOME_PASSED))
        return id
    }

    @Test
    fun importingTwiceAddsNothing() = runBlocking {
        val id = seed()
        val json = BackupManager.export(repository)
        BackupManager.import(repository, json)
        BackupManager.import(repository, json)
        assertEquals(1, repository.getAllHabitsSync().size)
        assertEquals(1, repository.getRelapsesForHabitSync(id).size)
        assertEquals(1, repository.getUrgesForHabit(id).first().size)
    }

    @Test
    fun restoresIntoAnEmptyApp() = runBlocking {
        seed()
        val json = BackupManager.export(repository)
        repository.getAllHabitsSync().forEach { repository.deleteHabit(it) }
        BackupManager.import(repository, json)
        val habit = repository.getAllHabitsSync().single()
        assertEquals(2000L, habit.lastOccurrenceTimestamp)
        assertEquals(4, repository.getUrgesForHabit(habit.id).first().single().intensity)
    }

    @Test
    fun brokenFileChangesNothing() = runBlocking {
        val json = """{"app":"AYIK","formatVersion":1,"habits":[
            {"name":"ok","createdTimestamp":1},{"name":"bad","createdTimestamp":2,"relapses":[{}]}]}"""
        assertTrue(runCatching { BackupManager.import(repository, json) }.isFailure)
        assertEquals(0, repository.getAllHabitsSync().size)
    }

    @Test
    fun milestonesUseTheirRealDateAndFollowTheStartDate() = runBlocking {
        val now = System.currentTimeMillis()
        val created = now - TimeUnit.DAYS.toMillis(30)
        val id = repository.insertHabitReturningId(Habit(name = "M", lastOccurrenceTimestamp = created, createdTimestamp = created)).toInt()
        val habit = repository.getHabitByIdSync(id)!!
        MilestoneAwarder.check(context, repository, habit)
        val first = repository.getMilestonesForHabit(id).first()
        assertEquals(created + TimeUnit.DAYS.toMillis(1), first.first().achievedTimestamp)
        assertEquals(28, first.last().dayThreshold)

        MilestoneAwarder.changeStartDate(context, repository, habit.copy(createdTimestamp = now - TimeUnit.DAYS.toMillis(3)))
        assertEquals(listOf(1, 2, 3), repository.getMilestonesForHabit(id).first().map { it.dayThreshold })
        assertEquals(now - TimeUnit.DAYS.toMillis(3), repository.getHabitByIdSync(id)!!.lastOccurrenceTimestamp)
    }
}

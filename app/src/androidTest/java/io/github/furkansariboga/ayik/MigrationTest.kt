/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.furkansariboga.ayik.data.local.HabitDatabase
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Validates the hand-written Room migrations against the exported schemas (1.6 / 7.2).
 * Requires the schemas under app/schemas (generated when exportSchema = true).
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val testDb = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        HabitDatabase::class.java
    )

    @Test
    fun migrateAll_1_to_4() {
        // Create v1 with a seed row, then run all migrations and validate the final schema.
        helper.createDatabase(testDb, 1).apply {
            execSQL(
                "INSERT INTO habits (name, lastOccurrenceTimestamp) VALUES ('Legacy', 1000)"
            )
            close()
        }

        helper.runMigrationsAndValidate(
            testDb,
            4,
            true,
            HabitDatabase.MIGRATION_1_2,
            HabitDatabase.MIGRATION_2_3,
            HabitDatabase.MIGRATION_3_4
        )
    }
}

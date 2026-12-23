/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.di

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.furkansariboga.ayik.data.local.HabitDatabase
import io.github.furkansariboga.ayik.domain.repository.HabitRepository

/**
 * Hilt entry point so code that runs outside the normal Hilt-injected entry points
 * (Glance widgets, their receivers, the widget config activity) can obtain the SAME
 * singleton [HabitDatabase] the rest of the app uses, instead of building a second
 * Room instance against the same file (1.5).
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun habitDatabase(): HabitDatabase
    fun habitRepository(): HabitRepository
}

/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.android.EntryPointAccessors
import io.github.furkansariboga.ayik.di.WidgetEntryPoint
import java.util.concurrent.TimeUnit

/** Checks milestones in the background, so they are announced without opening the app. */
class MilestoneCheckWorker(appContext: Context, workerParams: WorkerParameters) :
    CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val repository = EntryPointAccessors
            .fromApplication(applicationContext, WidgetEntryPoint::class.java)
            .habitRepository()
        repository.getAllHabitsSync().forEach { MilestoneAwarder.check(applicationContext, repository, it) }
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "milestone_check_work"

        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<MilestoneCheckWorker>(6, TimeUnit.HOURS).build()
            )
        }
    }
}

/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.data.prefs

import android.content.Context
import android.content.SharedPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.furkansariboga.ayik.ui.theme.ThemeMode
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight, synchronous app-level preferences (non-sensitive): theme, dynamic color and
 * whether onboarding has been completed. Synchronous reads avoid a theme flash at startup.
 */
@Singleton
class AppPreferences @Inject constructor(@ApplicationContext context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("ayik_app_prefs", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
        set(value) { prefs.edit().putString(KEY_THEME, value.name).apply() }

    var dynamicColor: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC_COLOR, true)
        set(value) { prefs.edit().putBoolean(KEY_DYNAMIC_COLOR, value).apply() }

    var onboardingComplete: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_COMPLETE, false)
        set(value) { prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETE, value).apply() }

    // Saved with the install time: a backup restored on a new phone must not suppress the question.
    private val installTime = context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime

    var notificationPermissionAsked: Boolean
        get() = prefs.getLong(KEY_NOTIFICATION_PERMISSION_ASKED, 0L) == installTime
        set(value) { prefs.edit().putLong(KEY_NOTIFICATION_PERMISSION_ASKED, if (value) installTime else 0L).apply() }

    private companion object {
        const val KEY_NOTIFICATION_PERMISSION_ASKED = "notification_permission_asked_for_install"
        const val KEY_THEME = "theme_mode"
        const val KEY_DYNAMIC_COLOR = "dynamic_color"
        const val KEY_ONBOARDING_COMPLETE = "onboarding_complete"
    }
}

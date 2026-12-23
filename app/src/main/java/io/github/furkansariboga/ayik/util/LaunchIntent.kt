/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import android.content.Context
import android.content.Intent
import io.github.furkansariboga.ayik.MainActivity

/** Opens the app like its launcher icon does: a running copy comes back instead of a second one. */
fun launchAppIntent(context: Context): Intent =
    context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent(context, MainActivity::class.java)

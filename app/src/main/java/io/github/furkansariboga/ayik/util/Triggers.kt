/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import android.content.Context
import io.github.furkansariboga.ayik.R

/**
 * Relapse trigger tags. A stable canonical key is stored in the database (so analytics stay
 * consistent across language changes) while the UI shows a localized label (3.1).
 * Unknown/custom values fall back to their raw text.
 */
object Triggers {
    // key (stored) -> string resource (displayed)
    val all: List<Pair<String, Int>> = listOf(
        "Stress" to R.string.trigger_stress,
        "Boredom" to R.string.trigger_boredom,
        "Social" to R.string.trigger_social,
        "Loneliness" to R.string.trigger_loneliness,
        "Celebration" to R.string.trigger_celebration,
        "Other" to R.string.trigger_other
    )

    fun label(context: Context, key: String): String {
        val res = all.firstOrNull { it.first == key }?.second ?: return key
        return context.getString(res)
    }
}

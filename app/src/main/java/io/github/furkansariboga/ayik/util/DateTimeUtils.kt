/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.util

import java.util.Calendar
import java.util.TimeZone

/**
 * The Material date picker works with UTC midnights. These helpers convert between that and
 * the user's local date, so the picked day is the same day in every time zone.
 */
object DateTimeUtils {

    /** UTC midnight of the local calendar day that contains [localMillis]. */
    fun toPickerMillis(localMillis: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val local = Calendar.getInstance(zone).apply { timeInMillis = localMillis }
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /** Local time for the day in [pickerMillis] at [hour]:[minute], never later than [now]. */
    fun fromPicker(
        pickerMillis: Long,
        hour: Int,
        minute: Int,
        now: Long = System.currentTimeMillis(),
        zone: TimeZone = TimeZone.getDefault()
    ): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = pickerMillis }
        val local = Calendar.getInstance(zone).apply {
            clear()
            set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH), hour, minute)
        }
        return minOf(local.timeInMillis, now)
    }
}

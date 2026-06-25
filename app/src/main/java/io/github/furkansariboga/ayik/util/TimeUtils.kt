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
package io.github.furkansariboga.ayik.util

import android.content.Context
import io.github.furkansariboga.ayik.R
import java.util.concurrent.TimeUnit

object TimeUtils {
    fun formatElapsedTime(context: Context, millis: Long): String = formatElapsed(
        millis,
        daySuffix = context.getString(R.string.days),
        hourSuffix = context.getString(R.string.hours),
        minuteSuffix = context.getString(R.string.minutes),
        secondSuffix = context.getString(R.string.seconds)
    )

    /**
     * Pure, Context-free formatter so it is unit-testable (7.1). Negative durations (which
     * can occur with future timestamps after past-time logging, 1.3) are clamped to zero.
     */
    fun formatElapsed(millis: Long, daySuffix: String, hourSuffix: String, minuteSuffix: String, secondSuffix: String): String {
        val safe = millis.coerceAtLeast(0)
        val days = TimeUnit.MILLISECONDS.toDays(safe)
        val hours = TimeUnit.MILLISECONDS.toHours(safe) % 24
        val minutes = TimeUnit.MILLISECONDS.toMinutes(safe) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(safe) % 60

        return StringBuilder().apply {
            if (days > 0) append("${days}$daySuffix ")
            if (hours > 0 || days > 0) append("${hours}$hourSuffix ")
            if (minutes > 0 || hours > 0 || days > 0) append("${minutes}$minuteSuffix ")
            append("${seconds}$secondSuffix")
        }.toString()
    }
}

/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import io.github.furkansariboga.ayik.widget.WidgetHeatmapRenderer
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class WidgetHeatmapTest {
    /** Chile skips midnight when the clock changes; every later day must still be found. */
    @Test
    fun everyDayUsesItsNormalizedKey() {
        val old = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Santiago"))
            val created = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -400) }.timeInMillis
            val keys = WidgetHeatmapRenderer.buildDayTypeMap(created, emptyList(), emptyList()).keys
            assertEquals(401, keys.size)
            for (key in keys) {
                val midnight = Calendar.getInstance().apply {
                    timeInMillis = key
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                assertEquals(midnight, key)
            }
        } finally {
            TimeZone.setDefault(old)
        }
    }
}

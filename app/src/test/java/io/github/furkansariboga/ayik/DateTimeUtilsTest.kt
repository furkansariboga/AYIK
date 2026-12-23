/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik

import io.github.furkansariboga.ayik.util.DateTimeUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DateTimeUtilsTest {
    private fun at(zone: String, y: Int, m: Int, d: Int, h: Int, min: Int) =
        Calendar.getInstance(TimeZone.getTimeZone(zone)).apply { clear(); set(y, m, d, h, min) }.timeInMillis

    @Test
    fun pickingTheOfferedDayKeepsTheDate_inEveryZone() {
        for (id in listOf("America/Los_Angeles", "Europe/Istanbul", "Pacific/Auckland", "UTC")) {
            for (hour in listOf(0, 1, 12, 23)) {
                val local = at(id, 2026, Calendar.MARCH, 10, hour, 15)
                val zone = TimeZone.getTimeZone(id)
                val picked = DateTimeUtils.toPickerMillis(local, zone)
                assertEquals("$id $hour", local, DateTimeUtils.fromPicker(picked, hour, 15, Long.MAX_VALUE, zone))
            }
        }
    }

    @Test
    fun futureTimeIsLimitedToNow() {
        val now = at("UTC", 2026, Calendar.MARCH, 10, 9, 0)
        val zone = TimeZone.getTimeZone("UTC")
        assertEquals(now, DateTimeUtils.fromPicker(DateTimeUtils.toPickerMillis(now, zone), 23, 0, now, zone))
    }
}

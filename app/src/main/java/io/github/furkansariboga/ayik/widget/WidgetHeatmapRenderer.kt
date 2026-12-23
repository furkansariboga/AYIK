/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.RestToken
import java.util.Calendar
import kotlin.math.ceil
import kotlin.math.sqrt

object WidgetHeatmapRenderer {

    enum class DayType { EMPTY, CLEAN, RELAPSE, DIFFICULT, PAUSED }

    fun buildDayTypeMap(
        createdTimestamp: Long,
        relapses: List<Relapse>,
        restTokens: List<RestToken>
    ): Map<Long, DayType> {
        val map = mutableMapOf<Long, DayType>()

        relapses.forEach { r -> map[normalizeDay(r.timestamp)] = DayType.RELAPSE }

        restTokens.forEach { t ->
            val key = normalizeDay(t.timestamp)
            if (map[key] != DayType.RELAPSE) {
                map[key] = if (t.type == RestToken.TYPE_PAUSED) DayType.PAUSED else DayType.DIFFICULT
            }
        }

        val start = Calendar.getInstance().apply {
            timeInMillis = createdTimestamp
            // Step at noon: some time zones skip midnight on the day the clock changes.
            set(Calendar.HOUR_OF_DAY, 12); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val today = todayCal().apply { set(Calendar.HOUR_OF_DAY, 12) }
        val cur = start.clone() as Calendar
        while (!cur.after(today)) {
            val key = normalizeDay(cur.timeInMillis)
            if (!map.containsKey(key)) map[key] = DayType.CLEAN
            cur.add(Calendar.DAY_OF_YEAR, 1)
        }

        return map
    }

    /**
     * Square cells in one row of weeks, or in two when that makes the cells larger. [pitch] is the
     * distance between cell starts in pixels.
     */
    data class Grid(val weeks: Int, val bands: Int, val pitch: Float) {
        val columns: Int get() = (weeks + bands - 1) / bands
        val gap: Float get() = pitch * GAP
        val width: Float get() = columns * pitch - gap
        val height: Float get() = (bands * ROWS - 1) * pitch - gap

        /** The system rejects widgets with too many pixels. The launcher scales a smaller grid up. */
        fun limitedTo(pixels: Float): Grid =
            if (width * height <= pixels) this else copy(pitch = pitch * sqrt(pixels / (width * height)))
    }

    /** The grid with the largest cells that shows [weeks] weeks in [width] x [height] pixels. */
    fun grid(weeks: Int, width: Float, height: Float): Grid = (1..2).map { bands ->
        val columns = (weeks + bands - 1) / bands
        Grid(weeks, bands, minOf(width / (columns - GAP), height / (bands * ROWS - 1 - GAP)).coerceAtLeast(MIN_PITCH_PX))
    }.maxBy { it.pitch }

    /** Same-sized bitmaps to stack. [empty] and [clean] are white, for tinting. */
    class Layers(val empty: Bitmap, val clean: Bitmap, val events: Bitmap)

    fun render(dayTypeMap: Map<Long, DayType>, grid: Grid): Layers {
        fun newBitmap() = Bitmap.createBitmap(ceil(grid.width).toInt(), ceil(grid.height).toInt(), Bitmap.Config.ARGB_8888)
        val layers = Layers(newBitmap(), newBitmap(), newBitmap())
        val empty = Canvas(layers.empty)
        val clean = Canvas(layers.clean)
        val events = Canvas(layers.events)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val cell = grid.pitch - grid.gap
        val cornerR = cell * 0.22f
        val weeks = grid.weeks

        val today = todayCal()
        val startCal = Calendar.getInstance().apply {
            add(Calendar.WEEK_OF_YEAR, -(weeks - 1))
            set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }

        for (week in 0 until weeks) {
            for (day in 0..6) {
                val cur = startCal.clone() as Calendar
                cur.add(Calendar.WEEK_OF_YEAR, week)
                cur.set(Calendar.DAY_OF_WEEK, cur.firstDayOfWeek)
                cur.add(Calendar.DAY_OF_YEAR, day)
                cur.set(Calendar.HOUR_OF_DAY, 0); cur.set(Calendar.MINUTE, 0)
                cur.set(Calendar.SECOND, 0); cur.set(Calendar.MILLISECOND, 0)

                val type = if (cur.after(today)) DayType.EMPTY else dayTypeMap[cur.timeInMillis] ?: DayType.EMPTY
                val canvas = when (type) {
                    DayType.EMPTY -> empty
                    DayType.CLEAN -> clean
                    else -> events
                }
                paint.color = when (type) {
                    DayType.RELAPSE   -> RELAPSE_COLOR
                    DayType.DIFFICULT -> DIFFICULT_COLOR
                    DayType.PAUSED    -> PAUSED_COLOR
                    else              -> Color.WHITE
                }

                val x = (week % grid.columns) * grid.pitch
                val y = (week / grid.columns * ROWS + day) * grid.pitch
                canvas.drawRoundRect(RectF(x, y, x + cell, y + cell), cornerR, cornerR, paint)
            }
        }

        return layers
    }

    private fun normalizeDay(ts: Long): Long = Calendar.getInstance().apply {
        timeInMillis = ts
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun todayCal(): Calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    private const val GAP = 0.13f // of the pitch
    private const val ROWS = 8 // seven days and an empty row between bands
    private const val MIN_PITCH_PX = 4f

    val RELAPSE_COLOR:   Int = 0xFFEF5350.toInt()
    val DIFFICULT_COLOR: Int = 0xFFFFCA28.toInt()
    val PAUSED_COLOR:    Int = 0xFF4FC3F7.toInt()
}

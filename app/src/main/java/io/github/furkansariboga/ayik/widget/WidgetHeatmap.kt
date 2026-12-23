/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.widget

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.layout.Box
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import io.github.furkansariboga.ayik.R
import java.util.concurrent.TimeUnit

/** The tracker name, or a neutral title when the user hides names on the home screen. */
fun WidgetState.title(context: Context): String = when {
    habit == null -> context.getString(R.string.app_name)
    hideName -> context.getString(R.string.current_streak)
    else -> habit.name
}

/** Streak length with the unit abbreviations of the app language. */
@Composable
fun StreakText(context: Context, elapsed: Long, showMinutes: Boolean, fontSize: TextUnit) {
    val days = TimeUnit.MILLISECONDS.toDays(elapsed)
    val hours = TimeUnit.MILLISECONDS.toHours(elapsed) % 24
    val minutes = TimeUnit.MILLISECONDS.toMinutes(elapsed) % 60
    val text = "$days${context.getString(R.string.days)} $hours${context.getString(R.string.hours)}" +
        if (showMinutes) " $minutes${context.getString(R.string.minutes)}" else ""
    Text(
        text = text,
        style = TextStyle(fontWeight = FontWeight.Bold, fontSize = fontSize, color = GlanceTheme.colors.primary),
        maxLines = 1
    )
}

/**
 * The heatmap with square cells in the theme colors, as large as [area] allows. The theme colors are
 * tints and not part of the bitmaps, so the launcher can switch to dark theme without a redraw.
 */
@Composable
fun HeatmapImage(state: WidgetState, weeks: Int, area: DpSize, modifier: GlanceModifier) {
    val habit = state.habit ?: return
    val metrics = LocalContext.current.resources.displayMetrics
    val layers = remember(habit, state.relapses, state.restTokens, area, state.now / 3_600_000L) {
        WidgetHeatmapRenderer.render(
            dayTypeMap = WidgetHeatmapRenderer.buildDayTypeMap(habit.createdTimestamp, state.relapses, state.restTokens),
            grid = WidgetHeatmapRenderer.grid(
                weeks, area.width.coerceAtLeast(1.dp).value * metrics.density, area.height.coerceAtLeast(1.dp).value * metrics.density
            ).limitedTo(metrics.widthPixels * metrics.heightPixels / 8f)
        )
    }
    Box(modifier = modifier) {
        Layer(layers.empty, ColorFilter.tint(GlanceTheme.colors.surfaceVariant))
        Layer(layers.clean, ColorFilter.tint(GlanceTheme.colors.primary))
        Layer(layers.events, null)
    }
}

@Composable
private fun Layer(bitmap: Bitmap, colorFilter: ColorFilter?) = Image(
    provider = ImageProvider(bitmap),
    contentDescription = null,
    modifier = GlanceModifier.fillMaxSize(),
    contentScale = ContentScale.Fit,
    colorFilter = colorFilter
)

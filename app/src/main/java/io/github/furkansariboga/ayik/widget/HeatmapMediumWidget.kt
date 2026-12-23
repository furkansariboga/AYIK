/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.GlanceTheme
import androidx.glance.text.*
import io.github.furkansariboga.ayik.R
import io.github.furkansariboga.ayik.util.launchAppIntent
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class HeatmapMediumWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val states = WidgetState.observe(context, GlanceAppWidgetManager(context).getAppWidgetId(id))
        val initial = states.first()

        provideContent {
            val state by states.collectAsState(initial)
            val habit = state.habit
            val name = habit?.name ?: context.getString(R.string.app_name)
            val days = TimeUnit.MILLISECONDS.toDays(state.elapsed)
            val hours = TimeUnit.MILLISECONDS.toHours(state.elapsed) % 24
            val minutes = TimeUnit.MILLISECONDS.toMinutes(state.elapsed) % 60
            val isDark = (context.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val bitmap = remember(habit, state.relapses, state.restTokens, isDark, state.now / 3_600_000L) {
                habit?.let {
                    WidgetHeatmapRenderer.render(
                        createdTimestamp = it.createdTimestamp,
                        relapses = state.relapses,
                        restTokens = state.restTokens,
                        widthPx = 960,
                        heightPx = 200,
                        weeks = 24,
                        isDarkMode = isDark
                    )
                }
            }

            GlanceTheme {
                MediumContent(name, days, hours, minutes, bitmap)
            }
        }
    }
}

@Composable
private fun MediumContent(
    name: String,
    days: Long,
    hours: Long,
    minutes: Long,
    bitmap: android.graphics.Bitmap?
) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(16.dp)
            .background(GlanceTheme.colors.surface)
            .clickable(actionStartActivity(launchAppIntent(context)))
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = name,
            style = TextStyle(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = GlanceTheme.colors.onSurface
            ),
            maxLines = 1
        )
        Text(
            text = "${days}d ${hours}h ${minutes}m",
            style = TextStyle(
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = GlanceTheme.colors.primary
            )
        )
        if (bitmap != null) {
            Spacer(modifier = GlanceModifier.height(4.dp))
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = null,
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                contentScale = ContentScale.FillBounds
            )
        }
    }
}

class HeatmapMediumWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HeatmapMediumWidget()
}

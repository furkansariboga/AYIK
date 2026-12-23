/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import io.github.furkansariboga.ayik.R
import io.github.furkansariboga.ayik.util.launchAppIntent
import kotlinx.coroutines.flow.first

class HeatmapLargeWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val states = WidgetState.observe(context, GlanceAppWidgetManager(context).getAppWidgetId(id))
        val initial = states.first()

        provideContent {
            val state by states.collectAsState(initial)
            GlanceTheme { LargeContent(state) }
        }
    }
}

@Composable
private fun LargeContent(state: WidgetState) {
    val context = LocalContext.current
    // Below Android 13 the app language does not reach the application context.
    val texts = ContextCompat.getContextForLanguage(context)
    val size = LocalSize.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(16.dp)
            .background(GlanceTheme.colors.surface)
            .clickable(actionStartActivity(launchAppIntent(context)))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Header: name + streak | relapse count
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(
                    text = state.title(texts),
                    style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 14.sp, color = GlanceTheme.colors.onSurface),
                    maxLines = 1
                )
                StreakText(texts, state.elapsed, showMinutes = true, fontSize = 20.sp)
            }
            if (state.relapses.isNotEmpty()) {
                Text(
                    text = "× ${state.relapses.size}",
                    style = TextStyle(fontSize = 12.sp, color = GlanceTheme.colors.error)
                )
            }
        }

        // Dot map fills all remaining vertical space
        if (state.habit != null) {
            Spacer(modifier = GlanceModifier.height(6.dp))
            HeatmapImage(
                state, weeks = 52, area = DpSize(size.width - 24.dp, size.height - 88.dp),
                modifier = GlanceModifier.fillMaxWidth().defaultWeight()
            )
            Spacer(modifier = GlanceModifier.height(4.dp))
            LegendRow(
                clean = texts.getString(R.string.legend_clean),
                relapse = texts.getString(R.string.legend_relapse),
                difficult = texts.getString(R.string.legend_difficult),
                paused = texts.getString(R.string.legend_paused)
            )
        }
    }
}

/** Takes strings, not a context, so that it is redrawn when the language changes. */
@Composable
private fun LegendRow(clean: String, relapse: String, difficult: String, paused: String) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        LegendItem(GlanceTheme.colors.primary, clean)
        LegendItem(ColorProvider(Color(WidgetHeatmapRenderer.RELAPSE_COLOR)), relapse)
        LegendItem(ColorProvider(Color(WidgetHeatmapRenderer.DIFFICULT_COLOR)), difficult)
        LegendItem(ColorProvider(Color(WidgetHeatmapRenderer.PAUSED_COLOR)), paused)
    }
}

/** Its own row, because Glance drops everything after the tenth child of a container. */
@Composable
private fun LegendItem(color: ColorProvider, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = GlanceModifier.size(8.dp).cornerRadius(4.dp).background(color)) {}
        Spacer(modifier = GlanceModifier.width(3.dp))
        Text(text = label, style = TextStyle(fontSize = 9.sp, color = GlanceTheme.colors.onSurface), maxLines = 1)
        Spacer(modifier = GlanceModifier.width(8.dp))
    }
}

class HeatmapLargeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HeatmapLargeWidget()
}

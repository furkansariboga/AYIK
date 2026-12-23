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
import io.github.furkansariboga.ayik.util.launchAppIntent
import kotlinx.coroutines.flow.first

class HeatmapMediumWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val states = WidgetState.observe(context, GlanceAppWidgetManager(context).getAppWidgetId(id))
        val initial = states.first()

        provideContent {
            val state by states.collectAsState(initial)
            GlanceTheme { MediumContent(state) }
        }
    }
}

@Composable
private fun MediumContent(state: WidgetState) {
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
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = state.title(texts),
            style = TextStyle(fontWeight = FontWeight.Bold, fontSize = 13.sp, color = GlanceTheme.colors.onSurface),
            maxLines = 1
        )
        StreakText(texts, state.elapsed, showMinutes = true, fontSize = 18.sp)
        if (state.habit != null) {
            Spacer(modifier = GlanceModifier.height(4.dp))
            HeatmapImage(
                state, weeks = 24, area = DpSize(size.width - 24.dp, size.height - 58.dp),
                modifier = GlanceModifier.fillMaxWidth().defaultWeight()
            )
        }
    }
}

class HeatmapMediumWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = HeatmapMediumWidget()
}

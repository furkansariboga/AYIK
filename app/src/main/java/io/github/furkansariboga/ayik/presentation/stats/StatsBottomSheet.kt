/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.presentation.stats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.furkansariboga.ayik.R
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Milestone
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.RestToken
import io.github.furkansariboga.ayik.domain.model.Urge
import io.github.furkansariboga.ayik.presentation.components.MilestoneBadge
import io.github.furkansariboga.ayik.presentation.components.RelapseAnalyticsView
import io.github.furkansariboga.ayik.ui.theme.*
import io.github.furkansariboga.ayik.util.HabitStats
import io.github.furkansariboga.ayik.util.MilestoneAwarder
import io.github.furkansariboga.ayik.util.TimeUtils
import io.github.furkansariboga.ayik.util.Triggers
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsBottomSheet(
    habit: Habit,
    relapses: List<Relapse>,
    restTokens: List<RestToken>,
    milestones: List<Milestone>,
    urges: List<Urge>,
    onDeleteRelapse: (Relapse) -> Unit = {},
    onDeleteRestToken: (RestToken) -> Unit = {},
    onDeleteUrge: (Urge) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    var relapseToDelete by remember { mutableStateOf<Relapse?>(null) }
    var restTokenToDelete by remember { mutableStateOf<RestToken?>(null) }
    var urgeToDelete by remember { mutableStateOf<Urge?>(null) }

    val streakStart = habit.lastOccurrenceTimestamp
    val streakDays = HabitStats.cleanDays(System.currentTimeMillis(), streakStart)
    val streakMilestones = remember(streakStart, streakDays) { MilestoneAwarder.milestonesOf(context, habit.id, streakStart, streakDays) }
    val pastStreaks = remember(habit, relapses) { HabitStats.pastStreaks(habit.createdTimestamp, streakStart, relapses.map { it.timestamp }) }
    val acrossRelapses = remember(habit, pastStreaks, milestones) {
        HabitStats.milestonesAcrossRelapses(milestones, habit.createdTimestamp, pastStreaks.lastOrNull()?.days ?: streakDays)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
        LazyColumn(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            // Header
            item {
                Text(stringResource(R.string.stats), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                Text(habit.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Current streak card
            item {
                val daysSinceCreation = HabitStats.cleanDays(System.currentTimeMillis(), habit.createdTimestamp)
                Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer), shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.Star, null, tint = SavingsGold, modifier = Modifier.size(32.dp))
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(R.string.savings), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(String.format(Locale.getDefault(), "%.2f", HabitStats.savings(habit.dailyCost, streakDays)), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.height(4.dp))
                        Text("${stringResource(R.string.current_streak)}: $streakDays${stringResource(R.string.days)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        Text("${stringResource(R.string.total_days_clean)}: $daysSinceCreation", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        if (habit.dailyCost > 0) {
                            Text("${stringResource(R.string.daily_cost)}: ${String.format(Locale.getDefault(), "%.2f", habit.dailyCost)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        }
                        if (habit.dailyTimeMinutes > 0) {
                            Text("${stringResource(R.string.time_reclaimed)}: ${formatMinutes(HabitStats.reclaimedMinutes(habit.dailyTimeMinutes, streakDays))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                        }
                        Text("${stringResource(R.string.created_on)}: ${sdf.format(Date(habit.createdTimestamp))}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                    }
                }
            }

            // Milestones
            if (streakMilestones.isNotEmpty()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(stringResource(R.string.milestones), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        streakMilestones.reversed().forEach { milestone -> MilestoneBadge(milestone = milestone, modifier = Modifier.fillMaxWidth()) }
                    }
                }
            }

            // Past streaks: what each one reached, with its dates
            if (pastStreaks.isNotEmpty()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(stringResource(R.string.past_streaks), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                items(pastStreaks, key = { "streak_${it.end}" }) { streak ->
                    val earned = remember(streak) { MilestoneAwarder.milestonesOf(context, habit.id, streak.start, streak.days) }
                    PastCard(title = "${sdf.format(Date(streak.start))} – ${sdf.format(Date(streak.end))}", milestones = earned) {
                        Text(TimeUtils.formatElapsedTime(context, streak.end - streak.start), style = MaterialTheme.typography.bodyMedium)
                        if (habit.dailyCost > 0) {
                            Text("${stringResource(R.string.savings)}: ${String.format(Locale.getDefault(), "%.2f", HabitStats.savings(habit.dailyCost, streak.days))}", style = MaterialTheme.typography.bodySmall)
                        }
                        if (habit.dailyTimeMinutes > 0) {
                            Text("${stringResource(R.string.time_reclaimed)}: ${formatMinutes(HabitStats.reclaimedMinutes(habit.dailyTimeMinutes, streak.days))}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            if (acrossRelapses.isNotEmpty()) {
                item { PastCard(title = stringResource(R.string.milestones_across_relapses), milestones = acrossRelapses) }
            }

            // Relapse Analytics
            if (relapses.size >= 2) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(stringResource(R.string.relapse_analytics), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                }
                item { RelapseAnalyticsView(relapses = relapses) }
            }

            // Last 3 Relapses
            item { Text(stringResource(R.string.last_3_relapses), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            if (relapses.isEmpty()) {
                item { Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(12.dp)) {
                    Text(stringResource(R.string.no_relapses), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth().padding(16.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } }
            } else {
                val lastThree = relapses.take(3)
                itemsIndexed(lastThree) { _, relapse ->
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = RelapseRedLight), shape = RoundedCornerShape(12.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(sdf.format(Date(relapse.timestamp)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = RelapseRed)
                            if (relapse.trigger.isNotBlank()) { Text("${stringResource(R.string.trigger_label)}: ${Triggers.label(context, relapse.trigger)}", style = MaterialTheme.typography.bodySmall, color = RelapseRed.copy(alpha = 0.8f)) }
                            if (relapse.journalNote.isNotBlank()) { Text(relapse.journalNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
                        }
                    }
                }
            }

            // Average Time Between Relapses
            if (relapses.size >= 2) {
                item { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)); Text(stringResource(R.string.avg_time_last_3), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (relapses.size >= 3) { AverageRow(stringResource(R.string.avg_time_last_3), TimeUtils.formatElapsedTime(context, avgInterval(relapses.take(3)))) }
                        else { AverageRow(stringResource(R.string.avg_time_last_3), TimeUtils.formatElapsedTime(context, avgInterval(relapses.take(2)))) }
                        if (relapses.size >= 5) { AverageRow(stringResource(R.string.avg_time_last_5), TimeUtils.formatElapsedTime(context, avgInterval(relapses.take(5)))) }
                        else if (relapses.size in 2..4) { AverageRow(stringResource(R.string.avg_time_last_5), stringResource(R.string.not_enough_data)) }
                        if (relapses.size >= 10) { AverageRow(stringResource(R.string.avg_time_last_10), TimeUtils.formatElapsedTime(context, avgInterval(relapses.take(10)))) }
                        else if (relapses.size in 2..9) { AverageRow(stringResource(R.string.avg_time_last_10), stringResource(R.string.not_enough_data)) }
                    }
                }
            }

            // Urges
            if (urges.isNotEmpty()) {
                item {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(stringResource(R.string.urge_history), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
                    Text(stringResource(R.string.urge_summary, urges.size, urges.count { it.outcome == Urge.OUTCOME_PASSED }), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(urges.take(10), key = { "urge_${it.id}" }) { urge ->
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(12.dp)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(sdf.format(Date(urge.timestamp)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text(stringResource(R.string.urge_intensity_value, urge.intensity), style = MaterialTheme.typography.bodySmall)
                                if (urge.trigger.isNotBlank()) { Text("${stringResource(R.string.trigger_label)}: ${Triggers.label(context, urge.trigger)}", style = MaterialTheme.typography.bodySmall) }
                                if (urge.outcome == Urge.OUTCOME_PASSED) { Text(stringResource(R.string.urge_passed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                            }
                            IconButton(onClick = { urgeToDelete = urge }) {
                                Icon(Icons.Default.Delete, stringResource(R.string.delete_entry), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Rest Tokens
            if (restTokens.isNotEmpty()) {
                item { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)); Text(stringResource(R.string.rest_token_history), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)) }
                itemsIndexed(restTokens.take(10)) { _, token ->
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = RelapseYellowLight), shape = RoundedCornerShape(12.dp)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(if (token.type == RestToken.TYPE_DIFFICULT) stringResource(R.string.difficult) else stringResource(R.string.paused), fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium, color = RelapseYellow)
                                    Text(sdf.format(Date(token.timestamp)), style = MaterialTheme.typography.bodySmall, color = RelapseYellow)
                                }
                                if (token.note.isNotBlank()) { Text(token.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)) }
                            }
                            IconButton(onClick = { restTokenToDelete = token }) {
                                Icon(Icons.Default.Delete, stringResource(R.string.delete_entry), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Full Relapse History
            if (relapses.isNotEmpty()) {
                item { HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp)); Text(stringResource(R.string.relapse_history), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp)) }
                itemsIndexed(relapses) { index, relapse ->
                    val (bgColor, textColor) = when { index < 3 -> RelapseRedLight to RelapseRed; index < 5 -> RelapseYellowLight to RelapseYellow; index < 10 -> RelapseGreenLight to RelapseGreen; else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant }
                    var visible by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { visible = true }
                    AnimatedVisibility(visible = visible, enter = fadeIn(tween(300, delayMillis = index.coerceAtMost(5) * 50)) + slideInVertically(tween(300, delayMillis = index.coerceAtMost(5) * 50)) { it / 2 }) {
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = bgColor), shape = RoundedCornerShape(12.dp)) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("#${index + 1}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = textColor)
                                        Text(sdf.format(Date(relapse.timestamp)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = textColor)
                                    }
                                    if (relapse.trigger.isNotBlank()) { Text("${stringResource(R.string.trigger_label)}: ${Triggers.label(context, relapse.trigger)}", style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.8f)) }
                                    if (relapse.journalNote.isNotBlank()) { Text(relapse.journalNote, style = MaterialTheme.typography.bodySmall, color = textColor.copy(alpha = 0.7f), modifier = Modifier.padding(top = 2.dp)) }
                                }
                                IconButton(onClick = { relapseToDelete = relapse }) {
                                    Icon(Icons.Default.Delete, stringResource(R.string.delete_entry), Modifier.size(20.dp), tint = textColor.copy(alpha = 0.8f))
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    relapseToDelete?.let { relapse ->
        AlertDialog(
            onDismissRequest = { relapseToDelete = null },
            icon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.delete_entry), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.confirm_delete_relapse)) },
            confirmButton = {
                Button(onClick = { onDeleteRelapse(relapse); relapseToDelete = null }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { OutlinedButton(onClick = { relapseToDelete = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    urgeToDelete?.let { urge ->
        AlertDialog(
            onDismissRequest = { urgeToDelete = null },
            icon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.delete_entry), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.confirm_delete_urge)) },
            confirmButton = {
                Button(onClick = { onDeleteUrge(urge); urgeToDelete = null }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { OutlinedButton(onClick = { urgeToDelete = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    restTokenToDelete?.let { token ->
        AlertDialog(
            onDismissRequest = { restTokenToDelete = null },
            icon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.delete_entry), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.confirm_delete_rest_token)) },
            confirmButton = {
                Button(onClick = { onDeleteRestToken(token); restTokenToDelete = null }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { OutlinedButton(onClick = { restTokenToDelete = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }
}

@Composable
private fun PastCard(title: String, milestones: List<Milestone>, details: @Composable ColumnScope.() -> Unit = {}) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(12.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            details()
            if (milestones.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(milestones.reversed()) { MilestoneBadge(milestone = it, animate = false) }
                }
            }
        }
    }
}

private fun formatMinutes(total: Long): String = if (total >= 60) "${total / 60}h ${total % 60}m" else "${total}m"

@Composable
private fun AverageRow(label: String, value: String) {
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), shape = RoundedCornerShape(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

private fun avgInterval(relapses: List<Relapse>): Long =
    HabitStats.averageRelapseIntervalMillis(relapses.map { it.timestamp })

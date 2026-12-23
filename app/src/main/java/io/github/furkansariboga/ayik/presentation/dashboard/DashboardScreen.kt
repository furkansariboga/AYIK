/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.presentation.dashboard

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.furkansariboga.ayik.R
import io.github.furkansariboga.ayik.data.prefs.AppPreferences
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.RestToken
import io.github.furkansariboga.ayik.domain.model.Urge
import io.github.furkansariboga.ayik.presentation.HabitViewModel
import io.github.furkansariboga.ayik.presentation.components.DateTimePickerDialog
import io.github.furkansariboga.ayik.presentation.components.HeatmapView
import io.github.furkansariboga.ayik.presentation.components.MilestoneBadge
import io.github.furkansariboga.ayik.presentation.stats.StatsBottomSheet
import io.github.furkansariboga.ayik.presentation.urge.UrgeSheet
import io.github.furkansariboga.ayik.util.HabitStats
import io.github.furkansariboga.ayik.util.MilestoneAwarder
import io.github.furkansariboga.ayik.util.MilestoneUtils
import io.github.furkansariboga.ayik.util.TimeUtils
import io.github.furkansariboga.ayik.util.Triggers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SortOption(val labelRes: Int) {
    RECENT(R.string.sort_recent_relapse),
    NAME(R.string.sort_name),
    STREAK(R.string.sort_longest_streak),
    CREATED(R.string.sort_created)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: HabitViewModel, appPreferences: AppPreferences, onAddEntryClick: () -> Unit, onEditClick: (Int) -> Unit) {
    val context = LocalContext.current
    val habits by viewModel.habits.collectAsState()
    // Dialogs keep ids, not copies, so they never act on outdated data and survive rotation.
    var selectedIds by rememberSaveable { mutableStateOf(listOf<Int>()) }
    val selectedHabits = habits.filter { it.id in selectedIds }
    val isSelectionMode = selectedHabits.isNotEmpty()
    var relapseHabitId by rememberSaveable { mutableStateOf<Int?>(null) }
    var statsHabitId by rememberSaveable { mutableStateOf<Int?>(null) }
    var restTokenHabitId by rememberSaveable { mutableStateOf<Int?>(null) }
    var urgeHabitId by rememberSaveable { mutableStateOf<Int?>(null) }
    val habitToRelapse = habits.find { it.id == relapseHabitId }
    val habitForStats = habits.find { it.id == statsHabitId }
    val habitForRestToken = habits.find { it.id == restTokenHabitId }
    val habitForUrge = habits.find { it.id == urgeHabitId }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var sortOption by rememberSaveable { mutableStateOf(SortOption.RECENT) }

    // Relapse dialog state
    var relapseJournalNote by rememberSaveable { mutableStateOf("") }
    var relapseUrgeId by rememberSaveable { mutableStateOf<Int?>(null) } // the urge that led here, if any
    var relapseSelectedTrigger by rememberSaveable { mutableStateOf("") }
    var relapseTimestamp by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    // Rest token dialog state
    var restTokenTimestamp by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var restNote by rememberSaveable { mutableStateOf("") }
    var restType by rememberSaveable { mutableStateOf(RestToken.TYPE_DIFFICULT) }

    val openRelapseDialog: (Int, String, Int?) -> Unit = { habitId, trigger, urgeId ->
        relapseHabitId = habitId
        relapseUrgeId = urgeId
        relapseTimestamp = System.currentTimeMillis()
        relapseJournalNote = ""
        relapseSelectedTrigger = trigger
    }

    // A single date+time picker shared by both dialogs (1.3).
    var showDateTimePicker by rememberSaveable { mutableStateOf(false) }

    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    // One ticker for the whole screen instead of one per card (6.1).
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { currentTime = System.currentTimeMillis(); delay(1000) } }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val relapseRecordedText = stringResource(R.string.relapse_recorded)
    val undoText = stringResource(R.string.undo)
    val relapseUndoneText = stringResource(R.string.relapse_undone)

    BackHandler(enabled = isSelectionMode) { selectedIds = emptyList() }

    val sortedHabits = remember(habits, sortOption, currentTime) {
        when (sortOption) {
            SortOption.RECENT -> habits.sortedByDescending { it.lastOccurrenceTimestamp }
            SortOption.NAME -> habits.sortedBy { it.name.lowercase() }
            SortOption.STREAK -> habits.sortedBy { it.lastOccurrenceTimestamp } // oldest occurrence = longest streak
            SortOption.CREATED -> habits.sortedByDescending { it.createdTimestamp }
        }
    }

    // Ask once, when there is a tracker that can reach a milestone (Android 13+).
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(habits.isNotEmpty()) {
        if (habits.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !appPreferences.notificationPermissionAsked) {
            appPreferences.notificationPermissionAsked = true
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Check milestones for all habits periodically
    LaunchedEffect(habits) {
        habits.forEach { viewModel.checkAndAwardMilestones(it) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(visible = isSelectionMode, enter = slideInVertically() + fadeIn(), exit = slideOutVertically() + fadeOut()) {
                TopAppBar(
                    title = { Text(stringResource(R.string.selected_count, selectedHabits.size)) },
                    navigationIcon = { IconButton(onClick = { selectedIds = emptyList() }) { Icon(Icons.Default.Close, stringResource(R.string.cancel)) } },
                    actions = { IconButton(onClick = { showBulkDeleteConfirm = true }) { Icon(Icons.Default.Delete, stringResource(R.string.delete_selected)) } }
                )
            }

            if (habits.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        val infiniteTransition = rememberInfiniteTransition(label = "empty_pulse")
                        val alpha by infiniteTransition.animateFloat(initialValue = 0.4f, targetValue = 1f, animationSpec = infiniteRepeatable(tween(1500, easing = EaseInOutCubic), RepeatMode.Reverse), label = "alpha")
                        Text(text = stringResource(R.string.empty_dashboard), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha))
                    }
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!isSelectionMode && habits.size > 1) {
                        item { SortRow(sortOption = sortOption, onSortSelected = { sortOption = it }) }
                    }
                    items(sortedHabits, key = { it.id }) { habit ->
                        HabitItem(
                            habit = habit, viewModel = viewModel, currentTime = currentTime,
                            isSelected = habit.id in selectedIds,
                            isSelectionMode = isSelectionMode,
                            onLongClick = { selectedIds = selectedIds.toggle(habit.id) },
                            onClick = { if (isSelectionMode) selectedIds = selectedIds.toggle(habit.id) },
                            onEditClick = { onEditClick(habit.id) },
                            onUrgeClick = { urgeHabitId = habit.id },
                            onRelapseClick = { openRelapseDialog(habit.id, "", null) },
                            onStatsClick = { statsHabitId = habit.id },
                            onRestTokenClick = {
                                restTokenHabitId = habit.id
                                restTokenTimestamp = System.currentTimeMillis()
                                restNote = ""
                                restType = RestToken.TYPE_DIFFICULT
                            },
                            modifier = Modifier.animateItem(fadeInSpec = tween(300), fadeOutSpec = tween(300), placementSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
                        )
                    }
                    item {
                        Spacer(modifier = Modifier.height(80.dp))
                        Text(text = stringResource(R.string.disclaimer), style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(8.dp))
                    }
                }
            }
        }
        // Above the "+" button, which would otherwise cover "Undo".
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 80.dp))
    }

    // Relapse confirmation dialog with journal + time
    habitToRelapse?.let { habit ->
        AlertDialog(
            onDismissRequest = { relapseHabitId = null },
            icon = { Icon(Icons.Default.Refresh, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.relapse), fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.confirm_relapse))
                    HorizontalDivider()
                    WhenRow(timestampMillis = relapseTimestamp, formatted = sdf.format(Date(relapseTimestamp))) { showDateTimePicker = true }
                    Text(stringResource(R.string.relapse_journal_prompt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = relapseJournalNote, onValueChange = { relapseJournalNote = it },
                        label = { Text(stringResource(R.string.journal_note_optional)) },
                        modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4
                    )
                    Text(stringResource(R.string.trigger_optional), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Triggers.all.forEach { (key, labelRes) ->
                            FilterChip(
                                selected = relapseSelectedTrigger == key,
                                onClick = { relapseSelectedTrigger = if (relapseSelectedTrigger == key) "" else key },
                                label = { Text(stringResource(labelRes), style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    relapseHabitId = null
                    relapseUrgeId?.let { viewModel.setUrgeOutcome(it, Urge.OUTCOME_RELAPSED) }
                    viewModel.addRelapse(habit.id, relapseTimestamp, relapseJournalNote, relapseSelectedTrigger) { recorded ->
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(message = relapseRecordedText, actionLabel = undoText, duration = SnackbarDuration.Short)
                            if (result == SnackbarResult.ActionPerformed) {
                                viewModel.deleteRelapse(recorded)
                                snackbarHostState.showSnackbar(relapseUndoneText)
                            }
                        }
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { OutlinedButton(onClick = { relapseHabitId = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    // Rest Token dialog
    habitForRestToken?.let { habit ->
        AlertDialog(
            onDismissRequest = { restTokenHabitId = null },
            icon = { Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.tertiary) },
            title = { Text(stringResource(R.string.mark_day), fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.rest_token_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    WhenRow(timestampMillis = restTokenTimestamp, formatted = sdf.format(Date(restTokenTimestamp))) { showDateTimePicker = true }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = restType == RestToken.TYPE_DIFFICULT, onClick = { restType = RestToken.TYPE_DIFFICULT }, label = { Text(stringResource(R.string.difficult)) })
                        FilterChip(selected = restType == RestToken.TYPE_PAUSED, onClick = { restType = RestToken.TYPE_PAUSED }, label = { Text(stringResource(R.string.paused)) })
                    }
                    OutlinedTextField(value = restNote, onValueChange = { restNote = it }, label = { Text(stringResource(R.string.note_optional)) }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                }
            },
            confirmButton = { Button(onClick = { viewModel.addRestToken(habit.id, restType, restNote, restTokenTimestamp); restTokenHabitId = null }) { Text(stringResource(R.string.save)) } },
            dismissButton = { OutlinedButton(onClick = { restTokenHabitId = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    // Bulk delete confirmation (8)
    if (showBulkDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            icon = { Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.delete_selected), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.confirm_bulk_delete, selectedHabits.size)) },
            confirmButton = {
                Button(onClick = {
                    selectedHabits.forEach { viewModel.deleteHabit(it) }
                    selectedIds = emptyList(); showBulkDeleteConfirm = false
                }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { OutlinedButton(onClick = { showBulkDeleteConfirm = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    // Shared date → time picker
    if (showDateTimePicker && (habitToRelapse != null || habitForRestToken != null)) {
        DateTimePickerDialog(
            initialMillis = if (habitToRelapse != null) relapseTimestamp else restTokenTimestamp,
            onDismiss = { showDateTimePicker = false },
            onPicked = {
                if (habitToRelapse != null) relapseTimestamp = it else restTokenTimestamp = it
                showDateTimePicker = false
            }
        )
    }

    habitForUrge?.let { habit ->
        UrgeSheet(
            habit = habit, viewModel = viewModel,
            onDismiss = { urgeHabitId = null },
            onRelapsed = { urgeId, trigger -> urgeHabitId = null; openRelapseDialog(habit.id, trigger, urgeId) }
        )
    }

    // Stats bottom sheet
    habitForStats?.let { habit ->
        val relapses by remember(habit.id) { viewModel.getRelapsesForHabit(habit.id) }.collectAsState(initial = emptyList())
        val restTokens by remember(habit.id) { viewModel.getRestTokensForHabit(habit.id) }.collectAsState(initial = emptyList())
        val milestones by remember(habit.id) { viewModel.getMilestonesForHabit(habit.id) }.collectAsState(initial = emptyList())
        val urges by remember(habit.id) { viewModel.getUrgesForHabit(habit.id) }.collectAsState(initial = emptyList())
        StatsBottomSheet(
            habit = habit, relapses = relapses, restTokens = restTokens, milestones = milestones, urges = urges,
            onDeleteRelapse = { viewModel.deleteRelapse(it) },
            onDeleteRestToken = { viewModel.deleteRestToken(it) },
            onDeleteUrge = { viewModel.deleteUrge(it) },
            onDismiss = { statsHabitId = null }
        )
    }
}

private fun List<Int>.toggle(id: Int): List<Int> = if (id in this) this - id else this + id

@Composable
private fun WhenRow(timestampMillis: Long, formatted: String, onEdit: () -> Unit) {
    Column {
        Text(stringResource(R.string.when_did_it_happen), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        AssistChip(
            onClick = onEdit,
            label = { Text(formatted) },
            leadingIcon = { Icon(Icons.Default.DateRange, null, Modifier.size(18.dp)) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SortRow(sortOption: SortOption, onSortSelected: (SortOption) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box {
            TextButton(onClick = { expanded = true }) {
                Text(stringResource(R.string.sort), style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(2.dp))
                Text(stringResource(sortOption.labelRes), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.sort), Modifier.size(18.dp))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                SortOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(stringResource(option.labelRes)) },
                        onClick = { onSortSelected(option); expanded = false },
                        leadingIcon = { if (option == sortOption) Icon(Icons.Default.Check, null) else Spacer(Modifier.size(24.dp)) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HabitItem(
    habit: Habit, viewModel: HabitViewModel, currentTime: Long, isSelected: Boolean, isSelectionMode: Boolean,
    onLongClick: () -> Unit, onClick: () -> Unit, onEditClick: () -> Unit,
    onUrgeClick: () -> Unit, onRelapseClick: () -> Unit, onStatsClick: () -> Unit, onRestTokenClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isExpanded by remember { mutableStateOf(false) }
    val hasRelapsed = habit.lastOccurrenceTimestamp != habit.createdTimestamp

    val elapsedSinceLastOccurrence = currentTime - habit.lastOccurrenceTimestamp
    val formattedCurrentStreak = TimeUtils.formatElapsedTime(context, elapsedSinceLastOccurrence)

    val totalElapsed = currentTime - habit.createdTimestamp
    val formattedTotalTime = TimeUtils.formatElapsedTime(context, totalElapsed)

    // Collect data for expanded card
    val relapsesFlow = remember(habit.id) { viewModel.getRelapsesForHabit(habit.id) }
    val relapses by relapsesFlow.collectAsState(initial = emptyList())
    val restTokensFlow = remember(habit.id) { viewModel.getRestTokensForHabit(habit.id) }
    val restTokens by restTokensFlow.collectAsState(initial = emptyList())

    var appeared by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { appeared = true }
    val scale by animateFloatAsState(targetValue = if (appeared) 1f else 0.92f, animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow), label = "card_scale")

    Card(
        modifier = modifier.fillMaxWidth().scale(scale).combinedClickable(
            onClick = { if (isSelectionMode) onClick() else isExpanded = !isExpanded },
            onLongClick = onLongClick
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isSelected) 6.dp else 2.dp),
        shape = RoundedCornerShape(16.dp),
        colors = if (isSelected) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else CardDefaults.cardColors()
    ) {
        Column(modifier = Modifier.padding(16.dp).animateContentSize(spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow))) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(habit.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onEditClick, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Default.Edit, stringResource(R.string.edit), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Spacer(Modifier.height(8.dp))

            if (hasRelapsed) {
                Text(stringResource(R.string.current_streak), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(formattedCurrentStreak, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Medium,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary)

            if (hasRelapsed) {
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.total_time_clean), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formattedTotalTime, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            val streakDays = HabitStats.cleanDays(currentTime, habit.lastOccurrenceTimestamp)

            if (habit.dailyCost > 0) {
                Spacer(Modifier.height(4.dp))
                val savedAmount = HabitStats.savings(habit.dailyCost, streakDays)
                Text("${stringResource(R.string.savings)}: ${String.format(Locale.getDefault(), "%.2f", savedAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Expanded content
            if (isExpanded) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                if (habit.dailyTimeMinutes > 0) {
                    val totalMinutesReclaimed = HabitStats.reclaimedMinutes(habit.dailyTimeMinutes, streakDays)
                    val hoursReclaimed = totalMinutesReclaimed / 60
                    val minsRemaining = totalMinutesReclaimed % 60
                    val timeReclaimedText = if (hoursReclaimed > 0) "${hoursReclaimed}h ${minsRemaining}m" else "${minsRemaining}m"
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer), shape = RoundedCornerShape(12.dp)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(stringResource(R.string.time_reclaimed), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                Text(timeReclaimedText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                // Next milestone (8)
                val cleanDaysInt = streakDays.toInt()
                val nextMilestone = remember(cleanDaysInt) { MilestoneUtils.getNextMilestone(context, cleanDaysInt) }
                nextMilestone?.let { next ->
                    val daysLeft = (next.days - cleanDaysInt).coerceAtLeast(0)
                    val whenText = if (daysLeft <= 0) stringResource(R.string.milestone_today) else stringResource(R.string.milestone_in_days, daysLeft)
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), shape = RoundedCornerShape(12.dp)) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(next.emoji, style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(stringResource(R.string.next_milestone), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                Text("${next.label} · $whenText", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                Text(stringResource(R.string.activity_heatmap), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(4.dp))
                HeatmapView(createdTimestamp = habit.createdTimestamp, relapses = relapses, restTokens = restTokens, modifier = Modifier.fillMaxWidth())

                val milestones = remember(habit.lastOccurrenceTimestamp, streakDays) {
                    MilestoneAwarder.milestonesOf(context, habit.id, habit.lastOccurrenceTimestamp, streakDays)
                }
                if (milestones.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.milestones), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        milestones.takeLast(5).reversed().forEach { milestone -> MilestoneBadge(milestone = milestone) }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            FilledTonalButton(onClick = onUrgeClick, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.urge_button), style = MaterialTheme.typography.labelLarge)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRelapseClick, modifier = Modifier.weight(1f), colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                    Icon(Icons.Default.Refresh, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.relapse), style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(onClick = onRestTokenClick, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                    Icon(Icons.Default.Add, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.mark_day), style = MaterialTheme.typography.labelMedium)
                }
                FilledTonalButton(onClick = onStatsClick, modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)) {
                    Icon(Icons.Outlined.Info, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(stringResource(R.string.stats), style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

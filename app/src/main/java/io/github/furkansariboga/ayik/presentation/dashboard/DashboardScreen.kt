/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.presentation.dashboard

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.furkansariboga.ayik.R
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Milestone
import io.github.furkansariboga.ayik.domain.model.Relapse
import io.github.furkansariboga.ayik.domain.model.RestToken
import io.github.furkansariboga.ayik.presentation.HabitViewModel
import io.github.furkansariboga.ayik.presentation.components.HeatmapView
import io.github.furkansariboga.ayik.presentation.components.MilestoneBadge
import io.github.furkansariboga.ayik.presentation.stats.StatsBottomSheet
import io.github.furkansariboga.ayik.util.HabitStats
import io.github.furkansariboga.ayik.util.MilestoneUtils
import io.github.furkansariboga.ayik.util.TimeUtils
import io.github.furkansariboga.ayik.util.Triggers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class SortOption(val labelRes: Int) {
    RECENT(R.string.sort_recent_relapse),
    NAME(R.string.sort_name),
    STREAK(R.string.sort_longest_streak),
    CREATED(R.string.sort_created)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: HabitViewModel, onAddEntryClick: () -> Unit, onEditClick: (Int) -> Unit) {
    val context = LocalContext.current
    val habits by viewModel.habits.collectAsState()
    var selectedHabits by remember { mutableStateOf(setOf<Habit>()) }
    val isSelectionMode = selectedHabits.isNotEmpty()
    var habitToRelapse by remember { mutableStateOf<Habit?>(null) }
    var habitForStats by remember { mutableStateOf<Habit?>(null) }
    var relapsesList by remember { mutableStateOf<List<Relapse>>(emptyList()) }
    var restTokensList by remember { mutableStateOf<List<RestToken>>(emptyList()) }
    var milestonesList by remember { mutableStateOf<List<Milestone>>(emptyList()) }
    var habitForRestToken by remember { mutableStateOf<Habit?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(SortOption.RECENT) }

    // Relapse dialog state
    var relapseJournalNote by remember { mutableStateOf("") }
    var relapseSelectedTrigger by remember { mutableStateOf("") }
    var relapseTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // Rest token dialog state
    var restTokenTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // A single date+time picker flow shared by both dialogs (1.3).
    var pickerCallback by remember { mutableStateOf<((Long) -> Unit)?>(null) }
    var pickerInitialMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var pickedDateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showPickerDate by remember { mutableStateOf(false) }
    var showPickerTime by remember { mutableStateOf(false) }

    val sdf = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

    // One ticker for the whole screen instead of one per card (6.1).
    var currentTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { currentTime = System.currentTimeMillis(); delay(1000) } }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val relapseRecordedText = stringResource(R.string.relapse_recorded)
    val undoText = stringResource(R.string.undo)
    val relapseUndoneText = stringResource(R.string.relapse_undone)

    BackHandler(enabled = isSelectionMode) { selectedHabits = emptySet() }

    val sortedHabits = remember(habits, sortOption, currentTime) {
        when (sortOption) {
            SortOption.RECENT -> habits.sortedByDescending { it.lastOccurrenceTimestamp }
            SortOption.NAME -> habits.sortedBy { it.name.lowercase() }
            SortOption.STREAK -> habits.sortedBy { it.lastOccurrenceTimestamp } // oldest occurrence = longest streak
            SortOption.CREATED -> habits.sortedByDescending { it.createdTimestamp }
        }
    }

    // Collect relapses/rest tokens/milestones when stats sheet is shown
    habitForStats?.let { habit ->
        val relapsesFlow = remember(habit.id) { viewModel.getRelapsesForHabit(habit.id) }
        val relapsesState by relapsesFlow.collectAsState(initial = emptyList())
        val restTokensFlow = remember(habit.id) { viewModel.getRestTokensForHabit(habit.id) }
        val restTokensState by restTokensFlow.collectAsState(initial = emptyList())
        val milestonesFlow = remember(habit.id) { viewModel.getMilestonesForHabit(habit.id) }
        val milestonesState by milestonesFlow.collectAsState(initial = emptyList())
        LaunchedEffect(relapsesState) { relapsesList = relapsesState }
        LaunchedEffect(restTokensState) { restTokensList = restTokensState }
        LaunchedEffect(milestonesState) { milestonesList = milestonesState }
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
                    navigationIcon = { IconButton(onClick = { selectedHabits = emptySet() }) { Icon(Icons.Default.Close, stringResource(R.string.cancel)) } },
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
                            isSelected = selectedHabits.contains(habit),
                            isSelectionMode = isSelectionMode,
                            onLongClick = { selectedHabits = if (selectedHabits.contains(habit)) selectedHabits - habit else selectedHabits + habit },
                            onClick = { if (isSelectionMode) { selectedHabits = if (selectedHabits.contains(habit)) selectedHabits - habit else selectedHabits + habit } },
                            onEditClick = { onEditClick(habit.id) },
                            onRelapseClick = { habitToRelapse = habit; relapseTimestamp = System.currentTimeMillis(); relapseJournalNote = ""; relapseSelectedTrigger = "" },
                            onStatsClick = { habitForStats = habit },
                            onRestTokenClick = { habitForRestToken = habit; restTokenTimestamp = System.currentTimeMillis() },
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
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter))
    }

    // Relapse confirmation dialog with journal + time
    habitToRelapse?.let { habit ->
        AlertDialog(
            onDismissRequest = { habitToRelapse = null },
            icon = { Icon(Icons.Default.Refresh, null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(stringResource(R.string.relapse), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.confirm_relapse))
                    HorizontalDivider()
                    WhenRow(timestampMillis = relapseTimestamp, formatted = sdf.format(Date(relapseTimestamp))) {
                        pickerInitialMillis = relapseTimestamp
                        pickerCallback = { relapseTimestamp = it }
                        showPickerDate = true
                    }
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
                    viewModel.addRelapse(habit, relapseTimestamp, relapseJournalNote, relapseSelectedTrigger)
                    habitToRelapse = null
                    scope.launch {
                        val result = snackbarHostState.showSnackbar(message = relapseRecordedText, actionLabel = undoText, duration = SnackbarDuration.Short)
                        if (result == SnackbarResult.ActionPerformed) {
                            viewModel.undoLastRelapse()
                            snackbarHostState.showSnackbar(relapseUndoneText)
                        }
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.confirm)) }
            },
            dismissButton = { OutlinedButton(onClick = { habitToRelapse = null }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    // Rest Token dialog
    habitForRestToken?.let { habit ->
        var restNote by remember { mutableStateOf("") }
        var restType by remember { mutableStateOf(RestToken.TYPE_DIFFICULT) }
        AlertDialog(
            onDismissRequest = { habitForRestToken = null },
            icon = { Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.tertiary) },
            title = { Text(stringResource(R.string.mark_day), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.rest_token_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    WhenRow(timestampMillis = restTokenTimestamp, formatted = sdf.format(Date(restTokenTimestamp))) {
                        pickerInitialMillis = restTokenTimestamp
                        pickerCallback = { restTokenTimestamp = it }
                        showPickerDate = true
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = restType == RestToken.TYPE_DIFFICULT, onClick = { restType = RestToken.TYPE_DIFFICULT }, label = { Text(stringResource(R.string.difficult)) })
                        FilterChip(selected = restType == RestToken.TYPE_PAUSED, onClick = { restType = RestToken.TYPE_PAUSED }, label = { Text(stringResource(R.string.paused)) })
                    }
                    OutlinedTextField(value = restNote, onValueChange = { restNote = it }, label = { Text(stringResource(R.string.note_optional)) }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                }
            },
            confirmButton = { Button(onClick = { viewModel.addRestToken(habit.id, restType, restNote, restTokenTimestamp); habitForRestToken = null }) { Text(stringResource(R.string.save)) } },
            dismissButton = { OutlinedButton(onClick = { habitForRestToken = null }) { Text(stringResource(R.string.cancel)) } }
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
                    selectedHabits = emptySet(); showBulkDeleteConfirm = false
                }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { OutlinedButton(onClick = { showBulkDeleteConfirm = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }

    // Shared date → time picker
    if (showPickerDate) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = pickerInitialMillis)
        DatePickerDialog(
            onDismissRequest = { showPickerDate = false },
            confirmButton = {
                TextButton(onClick = {
                    pickedDateMillis = dateState.selectedDateMillis ?: pickerInitialMillis
                    showPickerDate = false; showPickerTime = true
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showPickerDate = false }) { Text(stringResource(android.R.string.cancel)) } }
        ) { DatePicker(state = dateState) }
    }
    if (showPickerTime) {
        val initCal = remember(pickerInitialMillis) { Calendar.getInstance().apply { timeInMillis = pickerInitialMillis } }
        val timeState = rememberTimePickerState(initialHour = initCal.get(Calendar.HOUR_OF_DAY), initialMinute = initCal.get(Calendar.MINUTE))
        AlertDialog(
            onDismissRequest = { showPickerTime = false },
            confirmButton = {
                TextButton(onClick = {
                    val cal = Calendar.getInstance().apply {
                        timeInMillis = pickedDateMillis
                        set(Calendar.HOUR_OF_DAY, timeState.hour); set(Calendar.MINUTE, timeState.minute)
                        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }
                    pickerCallback?.invoke(cal.timeInMillis)
                    showPickerTime = false
                }) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { showPickerTime = false }) { Text(stringResource(android.R.string.cancel)) } },
            text = { Column(horizontalAlignment = Alignment.CenterHorizontally) { TimePicker(state = timeState) } }
        )
    }

    // Stats bottom sheet
    habitForStats?.let { habit ->
        StatsBottomSheet(
            habit = habit, relapses = relapsesList, restTokens = restTokensList, milestones = milestonesList,
            onDeleteRelapse = { viewModel.deleteRelapse(it) },
            onDeleteRestToken = { viewModel.deleteRestToken(it) },
            onDismiss = { habitForStats = null; relapsesList = emptyList(); restTokensList = emptyList(); milestonesList = emptyList() }
        )
    }
}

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
    onRelapseClick: () -> Unit, onStatsClick: () -> Unit, onRestTokenClick: () -> Unit,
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
    val milestonesFlow = remember(habit.id) { viewModel.getMilestonesForHabit(habit.id) }
    val milestones by milestonesFlow.collectAsState(initial = emptyList())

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

            val daysSinceStart = HabitStats.cleanDays(currentTime, habit.createdTimestamp)

            if (habit.dailyCost > 0) {
                Spacer(Modifier.height(4.dp))
                val savedAmount = HabitStats.totalSavings(habit.dailyCost, daysSinceStart)
                Text("${stringResource(R.string.total_savings)}: ${String.format(Locale.getDefault(), "%.2f", savedAmount)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            // Expanded content
            if (isExpanded) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(Modifier.height(12.dp))

                if (habit.dailyTimeMinutes > 0) {
                    val totalMinutesReclaimed = HabitStats.reclaimedMinutes(habit.dailyTimeMinutes, daysSinceStart)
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
                val cleanDaysInt = daysSinceStart.toInt()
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

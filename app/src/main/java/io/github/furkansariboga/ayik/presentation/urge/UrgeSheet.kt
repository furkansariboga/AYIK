/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.presentation.urge

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.furkansariboga.ayik.R
import io.github.furkansariboga.ayik.domain.model.Habit
import io.github.furkansariboga.ayik.domain.model.Urge
import io.github.furkansariboga.ayik.presentation.HabitViewModel
import io.github.furkansariboga.ayik.util.Triggers
import kotlinx.coroutines.delay
import java.util.Locale

private const val WAIT_MILLIS = 5 * 60_000L

/**
 * "I have an urge right now": log strength and trigger, then wait it out with a slow breathing
 * guide. The urge is saved when the wait starts, so it counts even if the user leaves.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UrgeSheet(
    habit: Habit,
    viewModel: HabitViewModel,
    onDismiss: () -> Unit,
    onRelapsed: (urgeId: Int?, trigger: String) -> Unit
) {
    var intensity by rememberSaveable { mutableIntStateOf(Urge.DEFAULT_INTENSITY) }
    var trigger by rememberSaveable { mutableStateOf("") }
    var started by rememberSaveable { mutableStateOf(false) }
    var urgeId by rememberSaveable { mutableStateOf<Int?>(null) }
    var waitUntil by rememberSaveable { mutableLongStateOf(0L) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(stringResource(R.string.urge_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(habit.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!started) {
                Text(stringResource(R.string.urge_intro), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                Text(stringResource(R.string.urge_intensity), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (Urge.MIN_INTENSITY..Urge.MAX_INTENSITY).forEach { level ->
                        FilterChip(
                            selected = intensity == level,
                            onClick = { intensity = level },
                            label = { Text(String.format(Locale.getDefault(), "%d", level)) }
                        )
                    }
                }
                Text(stringResource(R.string.trigger_optional), style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Triggers.all.forEach { (key, labelRes) ->
                        FilterChip(
                            selected = trigger == key,
                            onClick = { trigger = if (trigger == key) "" else key },
                            label = { Text(stringResource(labelRes)) }
                        )
                    }
                }
                Button(
                    onClick = {
                        started = true
                        waitUntil = System.currentTimeMillis() + WAIT_MILLIS
                        viewModel.addUrge(habit.id, intensity, trigger) { urgeId = it }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(stringResource(R.string.urge_start)) }
            } else {
                WaitStep(
                    waitUntil = waitUntil,
                    onPassed = {
                        urgeId?.let { viewModel.setUrgeOutcome(it, Urge.OUTCOME_PASSED) }
                        onDismiss()
                    },
                    onWaitMore = { waitUntil = System.currentTimeMillis() + WAIT_MILLIS },
                    onRelapsed = { onRelapsed(urgeId, trigger) }
                )
            }
        }
    }
}

@Composable
private fun WaitStep(waitUntil: Long, onPassed: () -> Unit, onWaitMore: () -> Unit, onRelapsed: () -> Unit) {
    var remaining by remember(waitUntil) { mutableLongStateOf(waitUntil - System.currentTimeMillis()) }
    LaunchedEffect(waitUntil) {
        while (remaining > 0) {
            delay(250)
            remaining = waitUntil - System.currentTimeMillis()
        }
    }

    if (remaining > 0) {
        // 4 seconds in, 4 seconds out
        val breath by rememberInfiniteTransition(label = "breath").animateFloat(
            initialValue = 0.55f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(4000, easing = EaseInOutSine), RepeatMode.Reverse),
            label = "breath_scale"
        )
        Box(modifier = Modifier.size(180.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().scale(breath).background(MaterialTheme.colorScheme.primaryContainer, CircleShape))
            val seconds = (remaining + 999) / 1000
            Text(
                String.format(Locale.getDefault(), "%d:%02d", seconds / 60, seconds % 60),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Text(stringResource(R.string.urge_breathe), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    } else {
        Text(stringResource(R.string.urge_time_up), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }

    Button(onClick = onPassed, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.urge_passed)) }
    if (remaining <= 0) {
        FilledTonalButton(onClick = onWaitMore, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.urge_wait_more)) }
    }
    TextButton(onClick = onRelapsed) { Text(stringResource(R.string.urge_relapsed)) }
}

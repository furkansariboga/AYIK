/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.furkansariboga.ayik.util.DateTimeUtils
import java.util.Calendar

/** Asks for a date, then a time. It opens at [initialMillis] and never returns a future time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimePickerDialog(initialMillis: Long, onDismiss: () -> Unit, onPicked: (Long) -> Unit) {
    var pickedDate by rememberSaveable { mutableStateOf<Long?>(null) }
    val date = pickedDate

    if (date == null) {
        val dateState = rememberDatePickerState(
            initialSelectedDateMillis = DateTimeUtils.toPickerMillis(initialMillis),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) =
                    utcTimeMillis <= DateTimeUtils.toPickerMillis(System.currentTimeMillis())
                override fun isSelectableYear(year: Int) = year <= Calendar.getInstance().get(Calendar.YEAR)
            }
        )
        DatePickerDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    enabled = dateState.selectedDateMillis != null,
                    onClick = { pickedDate = dateState.selectedDateMillis }
                ) { Text(stringResource(android.R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } }
        ) { DatePicker(state = dateState) }
    } else {
        val initial = remember { Calendar.getInstance().apply { timeInMillis = initialMillis } }
        val timeState = rememberTimePickerState(
            initialHour = initial.get(Calendar.HOUR_OF_DAY),
            initialMinute = initial.get(Calendar.MINUTE)
        )
        AlertDialog(
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(onClick = { onPicked(DateTimeUtils.fromPicker(date, timeState.hour, timeState.minute)) }) {
                    Text(stringResource(android.R.string.ok))
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) { TimePicker(state = timeState) }
            }
        )
    }
}

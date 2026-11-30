package com.wattwise.designsystem.sheets

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

internal val SheetZone: ZoneId = ZoneId.of("Africa/Johannesburg")

// The date picker speaks "midnight UTC of the chosen day", so everything here uses that convention.
internal fun todayUtcMidnightMillis(): Long =
    LocalDate.now(SheetZone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

// An existing timestamp -> the picker's convention (used to pre-fill the date when editing).
internal fun utcMidnightMillisOf(instant: Instant): Long =
    instant.atZone(SheetZone).toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

internal fun formatPickedDate(utcMillis: Long): String =
    Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

// Today means "right now". Any earlier day means "midday on that day".
internal fun pickedInstant(pickedUtcMidnightMillis: Long, now: Instant): Instant {
    val picked = Instant.ofEpochMilli(pickedUtcMidnightMillis).atZone(ZoneOffset.UTC).toLocalDate()
    val today = now.atZone(SheetZone).toLocalDate()
    return if (picked == today) now else picked.atTime(12, 0).atZone(SheetZone).toInstant()
}

// 42.5 -> "42.5", 100.0 -> "100" (no trailing ".0"), for pre-filling text fields.
internal fun plainNumber(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

// A date picker that refuses future dates.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PastDatePickerDialog(
    initialMillis: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayUtcMidnightMillis()
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { pickerState.selectedDateMillis?.let(onConfirm); onDismiss() }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) { DatePicker(state = pickerState) }
}

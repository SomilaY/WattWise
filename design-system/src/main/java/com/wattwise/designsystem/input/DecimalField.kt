package com.wattwise.designsystem.input

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

// South African keyboards often type "2,45" with a comma. Accept both.
fun parseLocalizedDecimal(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()

// Up to 6 digits, then optionally one separator and up to 2 decimals.
private val decimalPattern = Regex("^\\d{0,6}([.,]\\d{0,2})?$")

@Composable
fun DecimalField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    prefix: String? = null,
    suffix: String? = null,
    error: String? = null,
    helper: String? = null,
    imeAction: ImeAction = ImeAction.Done,
) {
    OutlinedTextField(
        value = value,
        // A keystroke that would make the text invalid is simply ignored.
        onValueChange = { input -> if (decimalPattern.matches(input)) onValueChange(input) },
        modifier = modifier,
        label = { Text(label) },
        prefix = if (prefix != null) { { Text(prefix) } } else null,
        suffix = if (suffix != null) { { Text(suffix) } } else null,
        isError = error != null,
        supportingText = (error ?: helper)?.let { message -> { Text(message) } },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        shape = RoundedCornerShape(16.dp),
    )
}
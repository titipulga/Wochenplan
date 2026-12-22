package de.wochenplan.app.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import de.wochenplan.app.R
import de.wochenplan.app.ui.theme.AppColors
import de.wochenplan.app.util.formatMinute
import de.wochenplan.app.util.normalizeTimeDigits
import de.wochenplan.app.util.parseTimeDigits

/** Shows "0855" as "08:55" while the field itself only holds digits. */
private object ColonTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        if (text.length <= 2) return TransformedText(text, OffsetMapping.Identity)
        val shown = AnnotatedString(text.text.take(2) + ":" + text.text.drop(2))
        return TransformedText(shown, object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = if (offset <= 2) offset else offset + 1
            override fun transformedToOriginal(offset: Int) = if (offset <= 2) offset else offset - 1
        })
    }
}

/**
 * Exact-to-the-minute time input: type four digits or use the clock icon.
 * Reports null while the input is not a valid time.
 */
@Composable
fun TimeField(label: String, initialMinute: Int, onMinuteChange: (Int?) -> Unit, modifier: Modifier = Modifier) {
    fun digitsOf(minute: Int) = formatMinute(minute).replace(":", "")
    var value by remember { mutableStateOf(TextFieldValue(digitsOf(initialMinute))) }
    var focused by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    val minute = parseTimeDigits(value.text)

    OutlinedTextField(
        value = value,
        onValueChange = { input ->
            val digits = normalizeTimeDigits(input.text)
            value = if (digits == input.text) input else TextFieldValue(digits, TextRange(digits.length))
            onMinuteChange(parseTimeDigits(digits))
        },
        modifier = modifier.onFocusChanged {
            // Select everything on focus, so typing replaces the old time.
            if (it.isFocused && !focused) value = value.copy(selection = TextRange(0, value.text.length))
            focused = it.isFocused
        },
        label = { Text(label) },
        singleLine = true,
        isError = minute == null,
        visualTransformation = ColonTransformation,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MaterialTheme.typography.titleLarge,
        shape = RoundedCornerShape(12.dp),
        colors = appTextFieldColors(),
        trailingIcon = {
            IconButton({ showPicker = true }) {
                Icon(painterResource(R.drawable.ic_clock), "$label auf der Uhr wählen", tint = AppColors.TextSecondary)
            }
        },
    )
    if (showPicker) {
        TimePickerDialog(
            title = label,
            initialMinute = minute ?: initialMinute,
            onConfirm = {
                value = TextFieldValue(digitsOf(it))
                onMinuteChange(it)
            },
            onDismiss = { showPicker = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialog(title: String, initialMinute: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState((initialMinute / 60).coerceIn(0, 23), initialMinute % 60, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Surface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                TimePicker(
                    state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = AppColors.Elevated,
                        clockDialSelectedContentColor = Color.Black,
                        clockDialUnselectedContentColor = AppColors.TextPrimary,
                        selectorColor = AppColors.Done,
                        timeSelectorSelectedContainerColor = AppColors.DoneContainer,
                        timeSelectorSelectedContentColor = AppColors.Done,
                        timeSelectorUnselectedContainerColor = AppColors.Elevated,
                        timeSelectorUnselectedContentColor = AppColors.TextPrimary,
                    ),
                )
            }
        },
        confirmButton = {
            LinkButton("Übernehmen", { onConfirm(state.hour * 60 + state.minute); onDismiss() }, color = AppColors.Done)
        },
        dismissButton = { LinkButton("Abbrechen", onDismiss, color = AppColors.TextSecondary) },
    )
}

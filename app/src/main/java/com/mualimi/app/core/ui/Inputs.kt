package com.mualimi.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.mualimi.app.core.util.ArabicDates
import com.mualimi.app.presentation.theme.AppColors
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset

/** Read-only field that looks like AppTextField and opens something on click (dropdown/date/time). */
@Composable
fun PickerField(label: String, valueText: String, onClick: () -> Unit, modifier: Modifier = Modifier, trailing: String = "▾") {
    val shape = RoundedCornerShape(10.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = AppColors.TextMuted)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(shape).background(Color.White).border(1.5.dp, AppColors.InputBorder, shape)
                .clickable(onClick = onClick).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(valueText, style = MaterialTheme.typography.bodyLarge, color = AppColors.Text)
            Text(trailing, color = AppColors.TextMuted)
        }
    }
}

/** Dropdown with [options]; [extra] entries (e.g. "إدارة المواقع ›") are shown in teal after them. */
@Composable
fun DropdownField(
    label: String,
    valueText: String,
    options: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    extra: List<Pair<String, () -> Unit>> = emptyList(),
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        PickerField(label, valueText, onClick = { open = true })
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { i, o ->
                DropdownMenuItem(text = { Text(o, style = MaterialTheme.typography.bodyLarge) }, onClick = { open = false; onSelect(i) })
            }
            extra.forEach { (text, action) ->
                DropdownMenuItem(
                    text = { Text(text, style = MaterialTheme.typography.labelLarge, color = AppColors.Primary) },
                    onClick = { open = false; action() },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate, onChange: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    PickerField(label, ArabicDates.dateWithYear(date), { open = true }, modifier, trailing = "")
    if (open) {
        val state = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    open = false
                }) { Text("تأكيد", color = AppColors.Primary) }
            },
            dismissButton = { TextButton({ open = false }) { Text("إلغاء", color = AppColors.TextMuted) } },
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(label: String, time: LocalTime, onChange: (LocalTime) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    PickerField(label, ArabicDates.time(time), { open = true }, modifier, trailing = "")
    if (open) {
        val state = rememberTimePickerState(time.hour, time.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = { TextButton({ onChange(LocalTime.of(state.hour, state.minute)); open = false }) { Text("تأكيد", color = AppColors.Primary) } },
            dismissButton = { TextButton({ open = false }) { Text("إلغاء", color = AppColors.TextMuted) } },
            text = { TimePicker(state = state) },
            containerColor = Color.White,
        )
    }
}

/** Segmented choice (e.g. شهري | عدد حصص). */
@Composable
fun ToggleRow(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, text ->
            val on = i == selected
            Box(
                Modifier.weight(1f).heightIn(min = 44.dp).clip(shape)
                    .background(if (on) AppColors.Primary else Color.White)
                    .border(1.5.dp, AppColors.Primary, shape)
                    .clickable(role = Role.RadioButton) { onSelect(i) }.padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) { Text(text, style = MaterialTheme.typography.labelLarge, color = if (on) Color.White else AppColors.Primary) }
        }
    }
}

/** Pill chip (design `.ch`). */
@Composable
fun AppChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(99.dp)
    Text(
        text,
        modifier = modifier.clip(shape).background(if (selected) AppColors.Primary else Color.White)
            .border(1.5.dp, if (selected) AppColors.Primary else AppColors.InputBorder, shape)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) Color.White else AppColors.Text,
    )
}

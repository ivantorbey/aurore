package com.ivantorbey.aurore.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.ivantorbey.aurore.alarm.DayAlarm
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun PlanningScreen(schedule: List<DayAlarm>, onChange: (DayAlarm) -> Unit, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<DayAlarm?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader("Planning", onBack)
        Text(
            "Un réveil par jour, activé indépendamment.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        schedule.forEach { day -> DayRow(day, onEdit = { editing = day }, onToggle = { onChange(day.copy(enabled = it)) }) }
    }

    editing?.let { day ->
        TimeDialog(
            day = day,
            onDismiss = { editing = null },
            onConfirm = { minuteOfDay ->
                onChange(day.copy(minuteOfDay = minuteOfDay, enabled = true))
                editing = null
            },
        )
    }
}

@Composable
private fun DayRow(day: DayAlarm, onEdit: () -> Unit, onToggle: (Boolean) -> Unit) {
    val alpha by animateFloatAsState(if (day.enabled) 1f else 0.45f, label = "day")
    AuroreCard {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f).alpha(alpha).clickable(onClick = onEdit)) {
                Text(
                    day.day.getDisplayName(TextStyle.FULL, Locale.FRANCE).replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("%02d:%02d".format(day.hour, day.minute), style = MaterialTheme.typography.displayMedium)
            }
            Switch(checked = day.enabled, onCheckedChange = onToggle)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(day: DayAlarm, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val state = rememberTimePickerState(initialHour = day.hour, initialMinute = day.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(day.day.getDisplayName(TextStyle.FULL, Locale.FRANCE).replaceFirstChar { it.uppercase() }) },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

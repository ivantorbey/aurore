package com.ivantorbey.aurore.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.ivantorbey.aurore.ui.theme.LocalMood
import com.ivantorbey.aurore.ui.theme.Mood
import com.ivantorbey.aurore.ui.theme.Palette
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val FR = Locale.FRANCE

@Composable
fun HomeScreen(
    settings: SettingsUi,
    watchReachable: Boolean?,
    permissionsOk: Boolean,
    onStartTimer: () -> Unit,
    onCancelTimer: () -> Unit,
    onOpenPlanning: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenHistory: () -> Unit,
) {
    val mood = LocalMood.current
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Eyebrow(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM", FR)))
                Text(
                    if (mood == Mood.MORNING) "Bonjour" else "Bonsoir",
                    style = MaterialTheme.typography.displayMedium,
                )
            }
            WatchChip(watchReachable)
        }

        RotatingPhrase(Modifier.padding(vertical = 8.dp))

        if (!permissionsOk) {
            AuroreCard(onClick = onOpenSettings) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Warning, null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("Quelques autorisations manquent", style = MaterialTheme.typography.titleMedium)
                        Text("Sans elles, un réveil pourrait ne pas sonner.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        NextAlarmCard(settings.nextAlarm, onOpenPlanning)
        TimerCard(settings, onStartTimer, onCancelTimer)

        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            NavButton(Icons.Filled.DateRange, "Planning", onOpenPlanning)
            NavButton(Icons.AutoMirrored.Filled.List, "Historique", onOpenHistory)
            NavButton(Icons.Filled.Settings, "Réglages", onOpenSettings)
        }
    }
}

@Composable
private fun WatchChip(reachable: Boolean?) {
    val (color, label) = when (reachable) {
        true -> MaterialTheme.colorScheme.tertiary to "Montre"
        false -> Palette.Coral to "Montre absente"
        null -> MaterialTheme.colorScheme.onSurfaceVariant to "Montre…"
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusDot(color)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NextAlarmCard(next: ZonedDateTime?, onOpen: () -> Unit) {
    AuroreCard(onClick = onOpen) {
        Eyebrow("Prochain réveil")
        Spacer(Modifier.height(10.dp))
        if (next == null) {
            Text("Aucun réveil programmé", style = MaterialTheme.typography.headlineSmall)
            Text("Touchez pour régler votre semaine", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text(next.format(DateTimeFormatter.ofPattern("HH:mm", FR)), style = MaterialTheme.typography.displayLarge)
            Text(relativeDay(next), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun relativeDay(at: ZonedDateTime): String {
    val days = java.time.temporal.ChronoUnit.DAYS.between(LocalDate.now(), at.toLocalDate())
    val day = when (days) {
        0L -> "Aujourd'hui"
        1L -> "Demain"
        else -> at.format(DateTimeFormatter.ofPattern("EEEE", FR)).replaceFirstChar { it.uppercase() }
    }
    val minutes = java.time.Duration.between(ZonedDateTime.now(), at).toMinutes()
    val h = minutes / 60
    val m = minutes % 60
    val inText = if (h > 0) "dans $h h ${m.toString().padStart(2, '0')}" else "dans $m min"
    return "$day · $inText"
}

@Composable
private fun TimerCard(settings: SettingsUi, onStart: () -> Unit, onCancel: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val running = settings.timerEndAt > now
    LaunchedEffect(settings.timerEndAt) {
        while (settings.timerEndAt > System.currentTimeMillis()) {
            now = System.currentTimeMillis()
            delay(250)
        }
        now = System.currentTimeMillis()
    }
    AuroreCard(Modifier.animateContentSize()) {
        Eyebrow("Minuteur", color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(10.dp))
        AnimatedContent(running, label = "timer") { isRunning ->
            if (isRunning) {
                val left = ((settings.timerEndAt - now) / 1000).coerceAtLeast(0)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "%02d:%02d".format(left / 60, left % 60),
                        style = MaterialTheme.typography.displayLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onCancel) { Text("Annuler") }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${settings.timerMinutes} min", style = MaterialTheme.typography.displayMedium, modifier = Modifier.weight(1f))
                    Button(onClick = onStart) { Text("Lancer") }
                }
            }
        }
    }
}

@Composable
private fun NavButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(onClick = onClick, modifier = Modifier.padding(4.dp)) {
            Icon(icon, contentDescription = label)
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

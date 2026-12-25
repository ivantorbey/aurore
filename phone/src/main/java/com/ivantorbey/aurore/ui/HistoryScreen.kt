package com.ivantorbey.aurore.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ivantorbey.aurore.data.HistoryEntry
import com.ivantorbey.aurore.data.Reflection
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(entries: List<HistoryEntry>, onBack: () -> Unit) {
    val fmt = DateTimeFormatter.ofPattern("EEE d MMM · HH:mm", Locale.FRANCE)
    LazyColumn(
        Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenHeader("Historique", onBack) }
        item { Summary(entries) }
        if (entries.isEmpty()) {
            item {
                Text(
                    "Tes réponses aux questions réflexives apparaîtront ici.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
        items(entries, key = { it.at }) { e ->
            AuroreCard {
                Row {
                    Eyebrow(
                        Instant.ofEpochMilli(e.at).atZone(ZoneId.systemDefault()).format(fmt),
                        Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Eyebrow(answerLabel(e.answer), color = answerColor(e.answer))
                }
                Spacer(Modifier.height(8.dp))
                Text(e.prompt, style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "${if (e.kind == "ALARM") "Réveil" else "Minuteur"} · ${pathLabel(e.path)} · ${formatDuration(e.durationSec)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun Summary(entries: List<HistoryEntry>) {
    if (entries.isEmpty()) return
    val last30 = entries.take(30)
    AuroreCard {
        Eyebrow("${last30.size} dernières réponses")
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.padding(horizontal = 4.dp)) {
            Reflection.entries.forEach { r ->
                Column(Modifier.weight(1f)) {
                    Text("${last30.count { it.answer == r.name }}", style = MaterialTheme.typography.headlineLarge, color = answerColor(r.name))
                    Text(r.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private fun answerLabel(name: String) = runCatching { Reflection.valueOf(name).label }.getOrDefault(name)

@Composable
private fun answerColor(name: String) = when (name) {
    Reflection.YES.name -> MaterialTheme.colorScheme.primary
    Reflection.RATHER_YES.name -> MaterialTheme.colorScheme.secondary
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

private fun formatDuration(sec: Long) = if (sec < 60) "$sec s pour s'arrêter" else "${sec / 60} min ${sec % 60} s pour s'arrêter"

/** Anciennes entrées : WALK / QUESTIONS ; nouvelles : la liste des étapes. */
private fun pathLabel(path: String) = when (path) {
    "WALK" -> "parcours Marche"
    "QUESTIONS" -> "parcours Questions"
    else -> path
}

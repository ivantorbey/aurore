package com.ivantorbey.aurore.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ivantorbey.aurore.BuildConfig
import com.ivantorbey.aurore.challenge.ChallengeEngine
import com.ivantorbey.aurore.challenge.Stage
import com.ivantorbey.aurore.data.FallbackMode
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: SettingsUi,
    watchTest: WatchTest,
    permissions: PermissionStatus,
    onPermissionsChanged: () -> Unit,
    onTestWatch: () -> Unit,
    onTestAlarm: () -> Unit,
    onTimerMinutes: (Int) -> Unit,
    onFallback: (FallbackMode) -> Unit,
    onStage: (Stage, Boolean) -> Unit,
    onSimulatedSteps: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader("Réglages", onBack)

        AuroreCard {
            Eyebrow("Montre")
            Spacer(Modifier.height(6.dp))
            SettingRow(
                "Tester la montre",
                when (watchTest) {
                    WatchTest.Idle -> "Courte vibration, avec accusé de réception."
                    WatchTest.Running -> "Envoi en cours…"
                    is WatchTest.Ok -> "La montre a répondu en ${watchTest.millis} ms."
                    WatchTest.Failed -> "Pas de réponse. L'app Aurore est-elle installée sur la montre ?"
                },
            ) {
                FilledTonalButton(onClick = onTestWatch, enabled = watchTest != WatchTest.Running) { Text("Tester") }
            }
        }

        AuroreCard {
            Eyebrow("Pour arrêter l'alerte")
            Text(
                "Les étapes cochées s'enchaînent dans cet ordre, au réveil comme à la fin du minuteur.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Stage.entries.forEach { stage ->
                val checked = stage in settings.stages
                val onlyOne = checked && settings.stages.size == 1
                SettingRow(stage.label, stageDescription(stage)) {
                    Switch(checked = checked, onCheckedChange = { onStage(stage, it) }, enabled = !onlyOne)
                }
            }
        }

        AuroreCard {
            Eyebrow("Si la montre ne répond pas")
            Spacer(Modifier.height(6.dp))
            FallbackOption(
                "Lumière puis vibration",
                "L'écran s'allume, puis le téléphone vibre de plus en plus fort.",
                settings.fallbackMode == FallbackMode.LIGHT_VIBRATE,
            ) { onFallback(FallbackMode.LIGHT_VIBRATE) }
            FallbackOption(
                "Lumière, vibration, puis sonnerie",
                "Comme ci-dessus, puis une sonnerie forte au bout d'une minute.",
                settings.fallbackMode == FallbackMode.LIGHT_VIBRATE_RING,
            ) { onFallback(FallbackMode.LIGHT_VIBRATE_RING) }
        }

        AuroreCard {
            Eyebrow("Minuteur")
            var minutes by remember(settings.timerMinutes) { mutableFloatStateOf(settings.timerMinutes.toFloat()) }
            SettingRow("Durée", "${minutes.roundToInt()} minutes")
            Slider(
                value = minutes,
                onValueChange = { minutes = it },
                onValueChangeFinished = { onTimerMinutes(minutes.roundToInt()) },
                valueRange = 5f..90f,
                steps = 16,
            )
        }

        AuroreCard {
            Eyebrow("Autorisations")
            PermissionList(permissions, onPermissionsChanged)
        }

        AuroreCard {
            Eyebrow("Essais")
            var scheduled by remember { mutableStateOf(false) }
            SettingRow("Réveil de test", if (scheduled) "Programmé dans 1 minute." else "Déclenche un réveil complet dans 1 minute.") {
                OutlinedButton(onClick = { onTestAlarm(); scheduled = true }) { Text("Programmer") }
            }
            SettingRow("Pas simulés", "Ajoute un bouton « +5 pas » pendant la marche.") {
                Switch(checked = settings.simulatedSteps, onCheckedChange = onSimulatedSteps)
            }
        }

        Text(
            "Aurore ${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Composable
private fun FallbackOption(title: String, subtitle: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected, onClick = onSelect, role = Role.RadioButton)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun stageDescription(stage: Stage) = when (stage) {
    Stage.WALK -> "${ChallengeEngine.WALK_TARGET} pas, téléphone en main."
    Stage.EASY -> "Calcul ou culture générale, en douceur."
    Stage.HARD -> "Une question qui demande d'être bien réveillé."
    Stage.REFLECT -> "Une question de développement perso : Oui, Plutôt oui ou Non."
}

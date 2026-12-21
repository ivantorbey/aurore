package com.ivantorbey.aurore.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(permissions: PermissionStatus, onPermissionsChanged: () -> Unit, onDone: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Eyebrow("Bienvenue")
        Text("Aurore", style = MaterialTheme.typography.displayLarge)
        Text(
            "Ta montre vibre doucement, puis de plus en plus. Pour l'arrêter, une seule voie : " +
                "un petit défi sur ton téléphone. Aucune sonnerie, sauf si la montre décroche.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        AuroreCard {
            Eyebrow("Pour que chaque réveil sonne")
            PermissionList(permissions, onPermissionsChanged)
        }
        Spacer(Modifier.height(8.dp))
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
            Text(if (permissions.essentialsOk) "C'est parti" else "Continuer quand même", style = MaterialTheme.typography.titleMedium)
        }
    }
}

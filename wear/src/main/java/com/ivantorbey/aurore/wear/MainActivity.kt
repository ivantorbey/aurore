package com.ivantorbey.aurore.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.Text
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.tasks.await

/** Écran unique, purement informatif : aucune action possible depuis la montre. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { StatusScreen() } }
    }
}

private val Amber = Color(0xFFF2B465)
private val Cyan = Color(0xFF6FD3E0)

@Composable
private fun StatusScreen() {
    val status by WatchState.status.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    var phoneConnected by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(Unit) {
        phoneConnected = runCatching {
            Wearable.getNodeClient(context).connectedNodes.await().isNotEmpty()
        }.getOrDefault(false)
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF1B1D24), Color(0xFF2A2730)))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text("Aurore", color = Amber, fontFamily = FontFamily.Serif, fontSize = 22.sp)
            Spacer(Modifier.height(8.dp))
            val (label, color) = when (status) {
                WatchStatus.IDLE -> when (phoneConnected) {
                    true -> "Téléphone connecté" to Cyan
                    false -> "Téléphone introuvable" to Color(0xFFE08A7A)
                    null -> "…" to Color.White
                }
                WatchStatus.ALERT -> "Réveil en cours\nRelève le défi sur ton téléphone" to Amber
                WatchStatus.RINGING -> "Connexion perdue\nAttrape ton téléphone" to Color(0xFFE08A7A)
            }
            Text(label, color = color, textAlign = TextAlign.Center, fontSize = 14.sp)
        }
    }
}

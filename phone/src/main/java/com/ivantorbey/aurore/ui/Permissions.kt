package com.ivantorbey.aurore.ui

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

data class PermissionStatus(
    val notifications: Boolean,
    val activity: Boolean,
    val exactAlarm: Boolean,
    val fullScreen: Boolean,
    val battery: Boolean,
) {
    /** Le comptage de pas est facultatif : sans lui, le défi propose les questions. */
    val essentialsOk: Boolean get() = notifications && exactAlarm && fullScreen && battery
}

fun readPermissions(context: Context): PermissionStatus {
    fun granted(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
    return PermissionStatus(
        notifications = granted(Manifest.permission.POST_NOTIFICATIONS),
        activity = granted(Manifest.permission.ACTIVITY_RECOGNITION),
        exactAlarm = context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
        fullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent(),
        battery = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
    )
}

/** Liste des autorisations avec leur état ✓ / bouton. [status] est relu par l'appelant à chaque retour sur l'app. */
@Composable
fun PermissionList(status: PermissionStatus, onChanged: () -> Unit) {
    val context = LocalContext.current
    val runtime = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onChanged() }
    val pkg = Uri.parse("package:${context.packageName}")

    Column {
        PermissionRow("Notifications", "La notification discrète qui ouvre le défi.", status.notifications) {
            runtime.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        PermissionRow("Alarmes exactes", "Le réveil sonne à la minute près.", status.exactAlarm) {
            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, pkg))
        }
        PermissionRow("Écran en cas de secours", "Allume l'écran si la montre ne répond pas.", status.fullScreen) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, pkg))
            }
        }
        PermissionRow("Pas d'optimisation de batterie", "Android ne met pas Aurore en veille.", status.battery) {
            @Suppress("BatteryLife")
            context.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, pkg))
        }
        PermissionRow("Activité physique", "Compter tes pas pendant le défi Marche.", status.activity) {
            runtime.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }
}

@Composable
private fun PermissionRow(title: String, subtitle: String, ok: Boolean, onFix: () -> Unit) {
    SettingRow(title, subtitle) {
        if (ok) {
            Icon(Icons.Filled.CheckCircle, contentDescription = "Accordée", tint = MaterialTheme.colorScheme.tertiary)
        } else {
            FilledTonalButton(onClick = onFix) { Text("Autoriser") }
        }
    }
}

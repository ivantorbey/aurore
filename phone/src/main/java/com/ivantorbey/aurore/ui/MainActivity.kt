package com.ivantorbey.aurore.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ivantorbey.aurore.alert.AlertService
import com.ivantorbey.aurore.alert.AlertState
import com.ivantorbey.aurore.data.Prefs
import com.ivantorbey.aurore.ui.theme.AuroreBackground
import com.ivantorbey.aurore.ui.theme.AuroreTheme
import com.ivantorbey.aurore.ui.theme.LocalMood
import com.ivantorbey.aurore.ui.theme.Mood

private enum class Screen { HOME, PLANNING, SETTINGS, HISTORY }

/**
 * Activité unique. Pendant une alerte, elle n'affiche que le défi. Elle ne s'affiche jamais
 * par-dessus l'écran verrouillé : il faut déverrouiller le téléphone pour relever le défi.
 */
class MainActivity : ComponentActivity() {

    private var resumeTick by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            AuroreTheme {
                AuroreBackground {
                    AuroreRoot(resumeTick)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeTick++
        // Processus tué pendant une alerte : on la reprend (le défi n'est pas contournable).
        if (Prefs(this).activeAlert != null && AlertState.current.value == null) AlertService.resume(this)
        AlertState.setAppVisible(true)
    }

    override fun onPause() {
        AlertState.setAppVisible(false)
        super.onPause()
    }
}

@Composable
private fun AuroreRoot(resumeTick: Int) {
    val vm: MainViewModel = viewModel()
    val challengeVm: ChallengeViewModel = viewModel()
    val context = LocalContext.current

    val alert by AlertState.current.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val reachable by vm.watchReachable.collectAsStateWithLifecycle()
    val watchTest by vm.watchTest.collectAsStateWithLifecycle()
    val history by vm.historyEntries.collectAsStateWithLifecycle()

    var permissionTick by remember { mutableIntStateOf(0) }
    val permissions = remember(resumeTick, permissionTick) { readPermissions(context) }
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }

    LaunchedEffect(resumeTick) { vm.refresh() }

    // Icônes de barre d'état lisibles sur le fond clair du matin comme sur le graphite du soir.
    val view = LocalView.current
    val mood = LocalMood.current
    LaunchedEffect(mood) {
        val window = (view.context as? ComponentActivity)?.window ?: return@LaunchedEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = mood == Mood.MORNING
            isAppearanceLightNavigationBars = mood == Mood.MORNING
        }
    }

    val current = alert
    when {
        current != null -> ChallengeScreen(current, challengeVm)
        !settings.onboarded -> OnboardingScreen(permissions, { permissionTick++ }, vm::finishOnboarding)
        else -> {
            BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }
            AnimatedContent(
                targetState = screen,
                transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(200)) },
                label = "screen",
            ) { s ->
                when (s) {
                    Screen.HOME -> HomeScreen(
                        settings = settings,
                        watchReachable = reachable,
                        permissionsOk = permissions.essentialsOk,
                        onStartTimer = vm::startTimer,
                        onCancelTimer = vm::cancelTimer,
                        onOpenPlanning = { screen = Screen.PLANNING },
                        onOpenSettings = { screen = Screen.SETTINGS },
                        onOpenHistory = { vm.refresh(); screen = Screen.HISTORY },
                    )
                    Screen.PLANNING -> PlanningScreen(settings.schedule, vm::setDay) { screen = Screen.HOME }
                    Screen.SETTINGS -> SettingsScreen(
                        settings = settings,
                        watchTest = watchTest,
                        permissions = permissions,
                        onPermissionsChanged = { permissionTick++ },
                        onTestWatch = vm::testWatch,
                        onTestAlarm = vm::testAlarmInOneMinute,
                        onTimerMinutes = vm::setTimerMinutes,
                        onFallback = vm::setFallback,
                        onStage = vm::setStage,
                        onSimulatedSteps = vm::setSimulatedSteps,
                        onBack = { screen = Screen.HOME },
                    )
                    Screen.HISTORY -> HistoryScreen(history) { screen = Screen.HOME }
                }
            }
        }
    }
}

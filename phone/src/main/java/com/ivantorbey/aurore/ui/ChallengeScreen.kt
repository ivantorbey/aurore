package com.ivantorbey.aurore.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ivantorbey.aurore.alert.AlertPhase
import com.ivantorbey.aurore.alert.AlertUi
import com.ivantorbey.aurore.challenge.ChallengeEngine
import com.ivantorbey.aurore.challenge.ChallengeStep
import com.ivantorbey.aurore.challenge.StepCounter
import com.ivantorbey.aurore.data.AlertKind
import com.ivantorbey.aurore.data.Reflection
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ChallengeScreen(alert: AlertUi, vm: ChallengeViewModel) {
    LaunchedEffect(alert.id) { vm.bind(alert) }
    BackHandler { /* pas d'échappatoire : seul le défi arrête l'alerte */ }
    val ui by vm.ui.collectAsStateWithLifecycle()
    val state = ui ?: return

    Column(
        Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow(if (alert.kind == AlertKind.ALARM) "Réveil" else "Fin du minuteur", Modifier.weight(1f))
            PhaseBadge(alert.phase)
        }
        RotatingPhrase(minLines = 3)
        ProgressDots(state.step)

        AnimatedContent(
            targetState = state.step,
            contentKey = { it::class to ((it as? ChallengeStep.Ask)?.question?.text) },
            transitionSpec = {
                (fadeIn(tween(450)) + slideInHorizontally(tween(450)) { it / 5 }) togetherWith fadeOut(tween(250))
            },
            label = "step",
        ) { step ->
            when (step) {
                is ChallengeStep.Walk -> WalkStep(state.steps, vm)
                is ChallengeStep.Ask -> AskStep(step, state.wrongCount, state.lastWrong, vm::answer)
                is ChallengeStep.Reflect -> ReflectStep(step.prompt, vm::reflect)
                is ChallengeStep.Done -> DoneStep()
            }
        }
    }
}

@Composable
private fun PhaseBadge(phase: AlertPhase) {
    val (label, color) = when (phase) {
        AlertPhase.CONNECTING -> "Connexion à la montre…" to MaterialTheme.colorScheme.onSurfaceVariant
        AlertPhase.WATCH -> "La montre vibre" to MaterialTheme.colorScheme.tertiary
        AlertPhase.RUPTURE -> "Connexion perdue" to MaterialTheme.colorScheme.error
        AlertPhase.FALLBACK -> "Montre injoignable" to MaterialTheme.colorScheme.error
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusDot(color)
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ProgressDots(step: ChallengeStep) {
    val index = when (step) {
        is ChallengeStep.Walk -> 0
        is ChallengeStep.Ask -> if (step.total == 1) 1 else step.number - 1
        is ChallengeStep.Reflect -> 2
        is ChallengeStep.Done -> 3
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(3) { i ->
            val active = i <= index
            val width by animateFloatAsState(if (i == index) 28f else 10f, spring(Spring.DampingRatioMediumBouncy), label = "dot")
            Box(
                Modifier
                    .height(6.dp)
                    .width(width.dp)
                    .background(
                        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        CircleShape,
                    ),
            )
        }
    }
}

@Composable
private fun WalkStep(steps: Int, vm: ChallengeViewModel) {
    val context = LocalContext.current
    var permissionAsked by remember { mutableStateOf(false) }
    var canCount by remember { mutableStateOf(StepCounter.hasPermission(context) && StepCounter.hasSensor(context)) }
    var showSwitch by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionAsked = true
        canCount = granted && StepCounter.hasSensor(context)
    }

    if (canCount) {
        DisposableEffect(Unit) {
            val counter = StepCounter(context, vm::onSteps)
            if (!counter.start()) canCount = false
            onDispose { counter.stop() }
        }
    }

    AuroreCard {
        Text("Marche", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Fais ${ChallengeEngine.WALK_TARGET} pas, téléphone en main.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        StepRing(steps, ChallengeEngine.WALK_TARGET, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(24.dp))

        if (!canCount) {
            Text(
                if (!StepCounter.hasSensor(context)) "Aucun podomètre détecté sur ce téléphone."
                else "Aurore a besoin de l'accès à l'activité physique pour compter tes pas.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
            Spacer(Modifier.height(8.dp))
            if (StepCounter.hasSensor(context) && !permissionAsked) {
                Button(onClick = { permissionLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) }) {
                    Text("Autoriser le comptage")
                }
            } else {
                Button(onClick = vm::switchToQuestions) { Text("Passer aux questions") }
            }
        }
        if (vm.simulatedSteps) {
            OutlinedButton(onClick = { vm.onSteps(steps + 5) }) { Text("+5 pas (mode test)") }
        }
        TextButton(onClick = { showSwitch = true }, modifier = Modifier.align(Alignment.End)) { Text("Je bloque") }
    }

    if (showSwitch) {
        AlertDialog(
            onDismissRequest = { showSwitch = false },
            title = { Text("Tu bloques ?") },
            text = { Text("Veux-tu plutôt passer à la phase questions ?") },
            confirmButton = {
                TextButton(onClick = { showSwitch = false; vm.switchToQuestions() }) { Text("Oui, les questions") }
            },
            dismissButton = { TextButton(onClick = { showSwitch = false }) { Text("Je continue") } },
        )
    }
}

@Composable
private fun StepRing(steps: Int, target: Int, modifier: Modifier = Modifier) {
    val progress by animateFloatAsState((steps.toFloat() / target).coerceIn(0f, 1f), tween(400), label = "ring")
    val track = MaterialTheme.colorScheme.outlineVariant
    val fill = MaterialTheme.colorScheme.primary
    Box(modifier.size(180.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
            drawArc(fill, -90f, 360f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$steps", style = MaterialTheme.typography.displayMedium)
            Text("sur $target pas", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AskStep(step: ChallengeStep.Ask, wrongCount: Int, lastWrong: Boolean, onAnswer: (Int) -> Unit) {
    val shake = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var seenWrongCount by remember { mutableStateOf(wrongCount) }
    LaunchedEffect(wrongCount) {
        if (wrongCount > seenWrongCount) {
            seenWrongCount = wrongCount
            scope.launch {
                for (x in listOf(18f, -14f, 10f, -6f, 0f)) shake.animateTo(x, tween(60))
            }
        }
    }
    val title = when {
        step.total == 1 -> "Une question"
        step.number == 1 -> "Question 1 · en douceur"
        else -> "Question 2 · on monte d'un cran"
    }
    AuroreCard(Modifier.offset { IntOffset(shake.value.roundToInt(), 0) }) {
        Eyebrow(title, color = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.height(12.dp))
        Text(step.question.text, style = MaterialTheme.typography.headlineMedium)
        if (lastWrong) {
            Spacer(Modifier.height(8.dp))
            Text("Pas tout à fait. Voici une autre question.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            step.question.choices.forEachIndexed { i, choice ->
                OutlinedButton(
                    onClick = { onAnswer(i) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
                ) {
                    Text(choice, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun ReflectStep(prompt: String, onReflect: (Reflection) -> Unit) {
    AuroreCard {
        Eyebrow("Un instant pour toi")
        Spacer(Modifier.height(12.dp))
        Text(prompt, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { onReflect(Reflection.YES) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(Reflection.YES.label, style = MaterialTheme.typography.titleMedium)
            }
            Button(
                onClick = { onReflect(Reflection.RATHER_YES) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) { Text(Reflection.RATHER_YES.label, style = MaterialTheme.typography.titleMedium) }
            OutlinedButton(onClick = { onReflect(Reflection.NO) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                Text(Reflection.NO.label, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
private fun DoneStep() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
        androidx.compose.animation.AnimatedVisibility(shown, enter = scaleIn(spring(Spring.DampingRatioMediumBouncy)) + fadeIn()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("☀", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                Text("C'est parti.", style = MaterialTheme.typography.headlineLarge)
                Text("La montre se tait.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

package com.ivantorbey.aurore.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalTime
import kotlinx.coroutines.delay

/** Ambiance selon l'heure : matin de 4 h à 18 h, soir de 18 h à 4 h. */
enum class Mood { MORNING, EVENING }

fun moodAt(time: LocalTime): Mood = if (time.hour in 4..17) Mood.MORNING else Mood.EVENING

val LocalMood = staticCompositionLocalOf { Mood.EVENING }

object Palette {
    val Graphite = Color(0xFF15161A)
    val GraphiteRaised = Color(0xFF1F2026)
    val GraphiteHigh = Color(0xFF2A2B32)
    val Amber = Color(0xFFE8B26A)
    val AmberSoft = Color(0xFFC9A27E)
    val Ivory = Color(0xFFECE6DC)
    val Muted = Color(0xFFA39E96)

    val Dawn = Color(0xFFFFF4E6)
    val Sky = Color(0xFFE4F5F7)
    val Cyan = Color(0xFF0E7C8C)
    val CyanBright = Color(0xFF6FD3E0)
    val Sunrise = Color(0xFFE39B3A)
    val Ink = Color(0xFF1E2328)
    val Coral = Color(0xFFE08A7A)
}

private val EveningColors = darkColorScheme(
    primary = Palette.Amber,
    onPrimary = Color(0xFF2A1B05),
    primaryContainer = Color(0xFF3A2E1F),
    onPrimaryContainer = Palette.Amber,
    secondary = Palette.AmberSoft,
    onSecondary = Color(0xFF2A1B05),
    secondaryContainer = Color(0xFF33291D),
    onSecondaryContainer = Palette.Amber,
    tertiary = Palette.CyanBright,
    tertiaryContainer = Color(0xFF173A40),
    onTertiaryContainer = Palette.CyanBright,
    background = Palette.Graphite,
    onBackground = Palette.Ivory,
    surface = Palette.GraphiteRaised,
    onSurface = Palette.Ivory,
    surfaceVariant = Palette.GraphiteHigh,
    onSurfaceVariant = Palette.Muted,
    surfaceContainer = Palette.GraphiteRaised,
    surfaceContainerHigh = Palette.GraphiteHigh,
    outline = Color(0xFF4A4A52),
    outlineVariant = Color(0xFF34353C),
    error = Palette.Coral,
)

private val MorningColors = lightColorScheme(
    primary = Palette.Cyan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEFF3),
    onPrimaryContainer = Color(0xFF053D45),
    secondary = Palette.Sunrise,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFBE3C2),
    onSecondaryContainer = Color(0xFF4A2C05),
    tertiary = Palette.Sunrise,
    tertiaryContainer = Color(0xFFFBE3C2),
    onTertiaryContainer = Color(0xFF4A2C05),
    background = Palette.Dawn,
    onBackground = Palette.Ink,
    surface = Color(0xFFFFFCF7),
    onSurface = Palette.Ink,
    surfaceVariant = Color(0xFFF3EBDF),
    onSurfaceVariant = Color(0xFF5E6266),
    surfaceContainer = Color(0xFFFFFCF7),
    surfaceContainerHigh = Color(0xFFF6EFE4),
    outline = Color(0xFFCFC6B8),
    outlineVariant = Color(0xFFE7DED1),
    error = Color(0xFFC0503E),
)

private fun typography(mood: Mood): Typography {
    val serif = FontFamily.Serif
    val displayWeight = if (mood == Mood.EVENING) FontWeight.Light else FontWeight.Normal
    return Typography(
        displayLarge = TextStyle(fontFamily = serif, fontWeight = displayWeight, fontSize = 56.sp, lineHeight = 60.sp, letterSpacing = (-1).sp),
        displayMedium = TextStyle(fontFamily = serif, fontWeight = displayWeight, fontSize = 44.sp, lineHeight = 50.sp),
        headlineLarge = TextStyle(fontFamily = serif, fontWeight = displayWeight, fontSize = 34.sp, lineHeight = 40.sp),
        headlineMedium = TextStyle(fontFamily = serif, fontWeight = FontWeight.Normal, fontSize = 26.sp, lineHeight = 32.sp),
        headlineSmall = TextStyle(fontFamily = serif, fontWeight = FontWeight.Normal, fontSize = 22.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, letterSpacing = 0.15.sp),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
        labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 15.sp, letterSpacing = 0.4.sp),
        labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 1.2.sp),
    )
}

private val AuroreShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(30.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Ambiance courante, réévaluée chaque minute. */
@Composable
fun rememberMood(): Mood {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            tick++
        }
    }
    return remember(tick) { moodAt(LocalTime.now()) }
}

@Composable
fun AuroreTheme(mood: Mood = rememberMood(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMood provides mood) {
        val colors = if (mood == Mood.MORNING) MorningColors else EveningColors
        MaterialTheme(colorScheme = colors, typography = typography(mood), shapes = AuroreShapes) {
            // Pas de Surface racine : sans ceci, le texte par défaut serait noir, illisible le soir.
            CompositionLocalProvider(LocalContentColor provides colors.onBackground, content = content)
        }
    }
}

/**
 * Fond vivant : dégradé de ciel + halo qui dérive lentement (soleil levant le matin,
 * lueur ambrée le soir).
 */
@Composable
fun AuroreBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val mood = LocalMood.current
    val drift by rememberInfiniteTransition(label = "halo").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(14_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift",
    )
    val sky = if (mood == Mood.MORNING) {
        listOf(Color(0xFFFFE9CF), Palette.Dawn, Palette.Sky)
    } else {
        listOf(Color(0xFF1B1C22), Palette.Graphite, Color(0xFF121317))
    }
    val halo = if (mood == Mood.MORNING) Color(0xFFFFC27A) else Palette.Amber
    val haloAlpha = if (mood == Mood.MORNING) 0.55f else 0.16f
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(sky))) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width * (0.25f + 0.5f * drift), size.height * (if (mood == Mood.MORNING) 0.12f else 0.08f))
            drawCircle(
                brush = Brush.radialGradient(listOf(halo.copy(alpha = haloAlpha), Color.Transparent), center, size.width * 0.75f),
                radius = size.width * 0.75f,
                center = center,
            )
            if (mood == Mood.MORNING) {
                val c2 = Offset(size.width * (0.9f - 0.3f * drift), size.height * 0.95f)
                drawCircle(
                    brush = Brush.radialGradient(listOf(Palette.CyanBright.copy(alpha = 0.22f), Color.Transparent), c2, size.width * 0.8f),
                    radius = size.width * 0.8f,
                    center = c2,
                )
            }
        }
        content()
    }
}

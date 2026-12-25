package com.grayguava.legato.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.grayguava.legato.settings.SEED_COLOR
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme

/**
 * The app theme. The scheme comes from, in order: the playing track's artwork
 * (when that option is on and a color has been read from it), Material You
 * wallpaper colors (Android 12+), or the chosen accent. Color changes animate,
 * so a new track's colors ease in rather than snap.
 */
/** The colour read from the playing song's cover, or null with nothing playing; set whatever the theme follows. */
public val LocalArtworkSeed: ProvidableCompositionLocal<Color?> = compositionLocalOf<Color?> { null }

@Composable
public fun LegatoTheme(
    artworkSeed: Color? = null,
    content: @Composable () -> Unit,
) {
    // The app's own colours are monochrome, on true black; the playing cover
    // keeps its own, where the player and the artwork pages use it.
    val generated = rememberDynamicColorScheme(
        seedColor = Color(SEED_COLOR),
        isDark = true,
        isAmoled = true,
        style = PaletteStyle.Monochrome,
    )
    val scheme = generated.toPureBlack()

    MaterialTheme(
        colorScheme = scheme.animated(),
        typography = AppTypography,
        shapes = AppShapes,
    ) {
        CompositionLocalProvider(
            LocalArtworkSeed provides artworkSeed,
            com.grayguava.legato.ui.components.LocalFocusRingColor provides MaterialTheme.colorScheme.primary,
        ) {
            content()
        }
    }
}

/**
 * A dark scheme seeded from artwork, for the full player: it always reads as
 * a dark, immersive surface whatever the app theme is.
 */
@Composable
public fun PlayerTheme(seed: Color?, neutral: Boolean = false, active: Boolean = true, content: @Composable () -> Unit) {
    val scheme = rememberDynamicColorScheme(
        seedColor = seed ?: Color(SEED_COLOR),
        isDark = true,
        isAmoled = true,
        style = PaletteStyle.Vibrant,
    )
    // Keep artwork-derived background tones even when the layout uses white controls.
    val playerScheme = if (neutral) scheme.copy(
        primary = Color.White, onPrimary = Color.Black, secondary = Color.White, tertiary = Color.White,
        background = Color(0xFF202023), surface = Color(0xFF202023), onSurface = Color.White,
        onBackground = Color.White, onSurfaceVariant = Color(0xFFCACACE),
        surfaceContainer = Color(0xFF2B2B2E), surfaceContainerHigh = Color(0xFF36363A),
    ) else scheme
    MaterialTheme(
        colorScheme = if (!active) MaterialTheme.colorScheme else playerScheme.animated(),
        typography = AppTypography,
        shapes = AppShapes,
    ) {
        content()
    }
}

/**
 * Black backgrounds with neutral gray cards, so color comes only from the
 * accent and the artwork, never from tinted surfaces.
 */
private fun ColorScheme.toPureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceVariant = Color(0xFF242426),
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0E0E0F),
    surfaceContainer = Color(0xFF1B1B1D),
    surfaceContainerHigh = Color(0xFF232325),
    surfaceContainerHighest = Color(0xFF2D2D30),
    onSurface = Color(0xFFF2F2F3),
    onBackground = Color(0xFFF2F2F3),
    onSurfaceVariant = Color(0xFF9A9AA0),
    outline = Color(0xFF4A4A4F),
    outlineVariant = Color(0xFF2E2E32),
    // iOS's red, so a destructive row and its button read the way they do on an iPhone.
    error = Color(0xFFFF453A),
    onError = Color.White,
)

/** The scheme with every colour easing to its new value, so a change of seed fades rather than snaps. */
@Composable
public fun ColorScheme.animated(): ColorScheme {
    val spec = tween<Color>(durationMillis = 600)
    @Composable
    fun Color.a() = animateColorAsState(this, spec, label = "scheme").value
    return copy(
        primary = primary.a(),
        onPrimary = onPrimary.a(),
        primaryContainer = primaryContainer.a(),
        onPrimaryContainer = onPrimaryContainer.a(),
        secondary = secondary.a(),
        onSecondary = onSecondary.a(),
        secondaryContainer = secondaryContainer.a(),
        onSecondaryContainer = onSecondaryContainer.a(),
        tertiary = tertiary.a(),
        tertiaryContainer = tertiaryContainer.a(),
        onTertiaryContainer = onTertiaryContainer.a(),
        background = background.a(),
        onBackground = onBackground.a(),
        surface = surface.a(),
        onSurface = onSurface.a(),
        surfaceVariant = surfaceVariant.a(),
        onSurfaceVariant = onSurfaceVariant.a(),
        surfaceContainerLowest = surfaceContainerLowest.a(),
        surfaceContainerLow = surfaceContainerLow.a(),
        surfaceContainer = surfaceContainer.a(),
        surfaceContainerHigh = surfaceContainerHigh.a(),
        surfaceContainerHighest = surfaceContainerHighest.a(),
        outline = outline.a(),
        outlineVariant = outlineVariant.a(),
    )
}

private val baseType = Typography()

/*
 * Mochy's stock Inter treatment: one bundled family, SemiBold and -0.05em
 * tracking across the Material roles. Explicit fontWeight values at
 * individual call sites still select heavier or lighter faces from the same
 * family; there is no user font choice.
 */
private fun mochyStyle(base: TextStyle): TextStyle = base.copy(
    fontFamily = Inter,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = (-0.05).em,
)
public val AppTypography: Typography = Typography(
    displayLarge = mochyStyle(baseType.displayLarge),
    displayMedium = mochyStyle(baseType.displayMedium),
    displaySmall = mochyStyle(baseType.displaySmall),
    headlineLarge = mochyStyle(baseType.headlineLarge),
    headlineMedium = mochyStyle(baseType.headlineMedium),
    headlineSmall = mochyStyle(baseType.headlineSmall),
    titleLarge = mochyStyle(baseType.titleLarge),
    titleMedium = mochyStyle(baseType.titleMedium),
    titleSmall = mochyStyle(baseType.titleSmall),
    bodyLarge = mochyStyle(baseType.bodyLarge),
    bodyMedium = mochyStyle(baseType.bodyMedium),
    bodySmall = mochyStyle(baseType.bodySmall),
    labelLarge = mochyStyle(baseType.labelLarge),
    labelMedium = mochyStyle(baseType.labelMedium),
    labelSmall = mochyStyle(baseType.labelSmall),
)

/** Large, heavy lyric lines, read at a glance from arm's length. */
public val LyricsTextStyle: TextStyle = TextStyle(
    fontFamily = Inter,
    fontSize = 42.5.sp,
    lineHeight = 51.25.sp,
    fontWeight = FontWeight.Bold,
    letterSpacing = (-0.05).em,
)

public val AppShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.5.dp),
    small = RoundedCornerShape(5.dp),
    medium = RoundedCornerShape(8.4.dp),
    large = RoundedCornerShape(12.6.dp),
    extraLarge = RoundedCornerShape(24.dp),
)


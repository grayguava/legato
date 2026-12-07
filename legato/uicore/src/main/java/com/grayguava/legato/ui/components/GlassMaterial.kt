package com.grayguava.legato.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.settings.GlassMode
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** The content layer that floating glass blurs, provided by the app shell. */
public val LocalHazeState: ProvidableCompositionLocal<HazeState?> = staticCompositionLocalOf<HazeState?> { null }

/**
 * The layer Liquid Glass refracts. Only floating chrome drawn outside that
 * layer gets one (the nav pill, mini player, player buttons): glass inside
 * the layer it samples would sample itself.
 */
public val LocalBackdrop: ProvidableCompositionLocal<LayerBackdrop?> = staticCompositionLocalOf<LayerBackdrop?> { null }

/** Lens refraction needs runtime shaders, which arrived in Android 13. */
public val liquidGlassSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

/** Blurring a recorded layer needs RenderEffect, which arrived in Android 12. */
public val backdropBlurSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** The glass layer the app is drawing now: static fills, smoke glass, or Liquid Glass. */
@Composable
public fun glassMode(): GlassMode {
    val ui by AppSettings.ui.collectAsState()
    return ui.glassMode
}

/** Whether surfaces blur what's behind them: every mode but [GlassMode.STATIC]. */
@Composable
public fun blurOn(): Boolean = glassMode() != GlassMode.STATIC

/** Whether glass blurs a recorded copy of what's behind it: Android 12+, blur not reduced. */
@Composable
public fun backdropBlurOn(): Boolean = backdropBlurSupported && blurOn()

@Composable
public fun liquidGlassOn(): Boolean = liquidGlassSupported && glassMode() == GlassMode.LIQUID

/**
 * The Liquid Glass figures, settled by hand on device and baked in: heavy
 * frost, strong colour lift, a deep lens with its fringe and depth shading.
 */
public object LiquidGlass {
    /** Frost on what's behind, in dp. */
    public const val BLUR: Float = 15f

    /** Colour lift; 1 leaves it alone. */
    public const val VIBRANCY: Float = 2.5f

    /** How far in from the edge the lens bends, as a share of the short side. */
    public const val LENS: Float = 0.6f

    /** How hard the rim pulls, as a multiple of [LENS]. */
    public const val REFRACTION: Float = 2f

    /** Split the light at the bend into a colour fringe. */
    public const val CHROMATIC_ABERRATION: Boolean = true

    /** Shade the bent band as if the glass were thicker. */
    public const val DEPTH_EFFECT: Boolean = true
}

/**
 * The charcoal iOS panels use. The dock and menus keep it for their solid
 * Static fill, where there is no blur to colour them.
 */
public val iosPanelFill: Color = Color(0xFF1C1C1E)

/**
 * Glass for floating controls, by the app's glass layer ([GlassMode]):
 *
 * - [GlassMode.LIQUID] (setting on, Android 13+): the content behind is blurred a
 *   little, bent at the edges by a lens and lifted by vibrancy, with a rim
 *   highlight, like Apple's material.
 * - [GlassMode.DEFAULT] (the default): a recorded copy of what's behind, blurred
 *   and tinted with a dark film; through Haze where only that is provided
 *   (older phones too).
 * - [GlassMode.STATIC]: solid fills - the static style, or inside the very layer
 *   glass would sample (a page's own buttons), where there's nothing to blur.
 *
 * [solid] is the fill used wherever there's no blur: Static, or a surface with
 * nothing to sample. Every layer keeps a hairline edge so the shape reads on
 * any background.
 *
 * [liquidFilm] dims Liquid Glass, which is nearly clear by default: the colour
 * is laid over what it blurs. The other layers ignore it.
 */
@Composable
public fun Modifier.glass(shape: Shape, tint: Color = MaterialTheme.colorScheme.surfaceContainerHigh, solid: Color? = null, liquidFilm: Color? = null): Modifier {
    val mode = glassMode()
    val haze = LocalHazeState.current
    val backdrop = LocalBackdrop.current
    val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val liquid = mode == GlassMode.LIQUID
    val look = if (liquid) LIQUID_LOOK else SMOKE_LOOK
    // A caller's own see-through tint wins; otherwise the look colours the glass.
    val colour = if (tint.alpha < 1f) tint else if (liquid) tint else smokeTint(tint, dark)
    if (backdrop != null && liquidGlassOn()) {
        // Apple's material: what's behind is softly frosted, so colours read
        // as glowing fields rather than detail; a deep lens at the edges that
        // bends it and splits the light into a colour fringe; vibrancy so the
        // colours glow through; and a bright specular rim that gives the glass
        // its edge. Blur, lift, lens and the two toggles are baked in ([LiquidGlass]).
        val film = liquidFilm ?: if (tint.alpha < 1f) tint else (if (dark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.2f))
        return this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                colorControls(saturation = LiquidGlass.VIBRANCY)
                blur(LiquidGlass.BLUR.dp.toPx())
                // A deep lens: content bends in at the edges and the light
                // splits into a fringe there, which is the refraction that
                // makes it read as glass rather than frosted plastic. It bends
                // the page's still wash, never scrolling content.
                val depth = minOf(LiquidGlass.LENS * size.minDimension, 30.dp.toPx())
                if (depth > 0f && LiquidGlass.REFRACTION > 0f) {
                    lens(depth, depth * LiquidGlass.REFRACTION, depthEffect = LiquidGlass.DEPTH_EFFECT, chromaticAberration = LiquidGlass.CHROMATIC_ABERRATION)
                }
            },
            highlight = { Highlight.Default },
            shadow = { Shadow.Default },
            // No inner shade. The library's is offset downwards, so on a short
            // control its core lands as a flat darker strip across the top,
            // ending in a visible edge: the two tones. The rim highlight already
            // gives the edge its depth, and without this the surface is one
            // colour, whatever the backdrop is.
            innerShadow = { InnerShadow(alpha = 0f) },
            onDrawSurface = { drawRect(film) },
        ).border(
            1.1.dp,
            // A lit rim, brightest where light would catch it (top left and bottom
            // right). Strong, like the bright bevel on BitChord's Liquid Glass.
            Brush.linearGradient(
                0f to Color.White.copy(alpha = if (dark) 0.6f else 0.85f),
                0.45f to Color.White.copy(alpha = if (dark) 0.14f else 0.3f),
                1f to Color.White.copy(alpha = if (dark) 0.44f else 0.65f),
            ),
            shape,
        )
    }
    if (backdrop != null && backdropBlurOn()) {
        // Smoke: the content behind, blurred and a little saturated, under the
        // dark film. It is the real content, moving as it scrolls.
        val film = if (tint.alpha < 1f) tint else colour.copy(alpha = look.tintAlpha)
        return this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                colorControls(saturation = look.saturation)
                blur(look.blur.toPx())
            },
            shadow = { Shadow.Default },
            onDrawSurface = { drawRect(film) },
        ).border(0.75.dp, edge, shape)
    }
    val base = this.clip(shape)
    val filled = if (haze == null || mode == GlassMode.STATIC) {
        base.background(solid ?: if (tint.alpha < 1f) tint else colour.copy(alpha = 0.96f))
    } else {
        base.hazeEffect(
            state = haze,
            style = HazeStyle(
                backgroundColor = MaterialTheme.colorScheme.background,
                tint = HazeTint(if (tint.alpha < 1f) tint else colour.copy(alpha = look.tintAlpha)),
                blurRadius = look.blur,
                noiseFactor = look.noise,
            ),
        )
    }
    return filled.border(0.75.dp, edge, shape)
}

/**
 * The Haze style matching the glass layer being drawn, for surfaces that blur
 * with Haze instead of the backdrop: the dock's smoke in Dynamic blur,
 * Liquid's thinner film in Liquid. Tints and blur radius come from the same
 * [SMOKE_LOOK] / [LIQUID_LOOK] the glass modifier uses.
 */
@Composable
public fun glassHazeStyle(backgroundColor: Color = MaterialTheme.colorScheme.background): HazeStyle {
    val liquid = liquidGlassOn()
    val look = if (liquid) LIQUID_LOOK else SMOKE_LOOK
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val film = if (liquid) surface else smokeTint(surface, MaterialTheme.colorScheme.surface.luminance() <= 0.5f)
    return HazeStyle(
        backgroundColor = backgroundColor,
        tint = HazeTint(film.copy(alpha = look.tintAlpha)),
        blurRadius = if (liquid) LiquidGlass.BLUR.dp else look.blur,
        noiseFactor = look.noise,
    )
}

/**
 * A page whose [overlay] (a top bar, floating buttons) is glass over the
 * page's own [content]. Glass drawn inside the layer it samples gets nothing
 * to blur, so the content is recorded here on its own and the overlay,
 * outside that recording, blurs and bends it.
 */
@Composable
public fun GlassPage(modifier: Modifier = Modifier, overlay: @Composable BoxScope.() -> Unit, content: @Composable BoxScope.() -> Unit) {
    val mode = glassMode()
    val haze = rememberHazeState()
    val backdrop = rememberLayerBackdrop()
    val sampled = backdropBlurOn()
    Box(modifier) {
        Box(
            Modifier.fillMaxSize()
                .then(if (sampled) Modifier.layerBackdrop(backdrop) else Modifier)
                // Inside the recording, so the glass never sees through to the sharp page.
                .background(MaterialTheme.colorScheme.background)
                .hazeSource(haze),
            content = content,
        )
        CompositionLocalProvider(
            LocalHazeState provides haze.takeIf { mode != GlassMode.STATIC },
            LocalBackdrop provides backdrop.takeIf { sampled },
        ) { overlay() }
    }
}

/**
 * A page whose [background] is the layer its glass bends: the wash of colour
 * behind the content, from a cover or a blurred photo. The glass is drawn
 * outside that recording, so it can sample it — recording the content itself
 * would make the glass draw the layer it is part of, and the render tree would
 * never finish preparing.
 *
 * Only Liquid Glass samples it; the other layers leave the page as it was.
 */
/**
 * The plane a page's own glass samples: flat today, and the slot a tint or the
 * playing song's colour can go in later without touching the glass above it.
 * Only Liquid Glass samples it; the other layers leave the page as it was.
 */
@Composable
public fun GlassBackground(
    modifier: Modifier = Modifier,
    background: @Composable BoxScope.() -> Unit = {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
    },
    content: @Composable BoxScope.() -> Unit,
) {
    val backdrop = rememberLayerBackdrop()
    val liquid = liquidGlassOn()
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().then(if (liquid) Modifier.layerBackdrop(backdrop) else Modifier),
            content = background,
        )
        CompositionLocalProvider(LocalBackdrop provides backdrop.takeIf { liquid }) {
            Box(Modifier.fillMaxSize(), content = content)
        }
    }
}

/** The numbers behind a glass look. */
internal data class GlassLook(
    val blur: Dp,
    val tintAlpha: Float,
    val noise: Float,
    val saturation: Float,
)

/** The app's glass: dark smoked glass with deep contrast. */
internal val SMOKE_LOOK = GlassLook(34.dp, 0.62f, 0.04f, 1.1f)

/**
 * Apple's Liquid Glass. The blur stays light, so what's behind reads as
 * itself, bent at the edges, rather than a frosted smear; the saturation
 * lift (the last figure) keeps the colours glowing through the film.
 */
internal val LIQUID_LOOK = GlassLook(20.dp, 0.30f, 0f, 2.0f)

/** The colour smoke washes the glass with, from the surface [base]. */
internal fun smokeTint(base: Color, dark: Boolean): Color =
    // Smoke stays dark in both themes, a little lighter in the light one so it isn't a hole.
    if (dark) lerp(base, Color.Black, 0.65f) else lerp(base, Color(0xFF3A3A42), 0.3f)

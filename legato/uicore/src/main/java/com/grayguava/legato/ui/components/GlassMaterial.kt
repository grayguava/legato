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
import dev.chrisbanes.haze.HazeInputScale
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
 * How far below full resolution a haze surface samples its source, by blur
 * radius in px (Mochy's table): a wide blur hides the lost detail, so
 * quarter size gives the same glass for a sixteenth of the pixels; small
 * radii keep full resolution. Pure, so haze effect scopes can call it.
 */
public fun glassInputScale(blurPx: Float): Float = when {
    blurPx >= 64f -> 0.25f
    blurPx >= 16f -> 0.5f
    else -> 1f
}

/**
 * BitChord's Liquid Glass figures, baked in: Apple-matched defaults. The
 * saturation the effects apply is [VIBRANCY] lifted from neutral the way
 * theirs is — 1 plus half of it — so 1.5 here reads as theirs does.
 */
public object LiquidGlass {
    /** Frost on what's behind, in dp. */
    public const val BLUR: Float = 8f

    /** Colour lift toward saturation; the applied saturation is 1 + half of this. */
    public const val VIBRANCY: Float = 1f

    /** How far in from the edge the lens bends, in dp before the cap below. */
    public const val LENS_HEIGHT: Float = 24f

    /** How far the rim pulls, in dp. */
    public const val LENS_AMOUNT: Float = 24f

    /** The most either lens figure may take, in dp. */
    public const val LENS_MAX: Float = 48f

    /** The colour laid over the glass, as a share of the theme tint. */
    public const val SURFACE_OPACITY: Float = 0.4f

    /** Split the light at the bend into a colour fringe. */
    public const val CHROMATIC_ABERRATION: Boolean = true

    /** Shade the bent band as if the glass were thicker. */
    public const val DEPTH_EFFECT: Boolean = true

    /** Frost instead of a lens, in performance mode: a wider blur, no bend. */
    public const val FROST_BLUR: Float = 16f

    /** The dock's matte obsidian film colour; translucent over the blur. */
    public val DOCK_BASE: Color = Color(0xFF101114)

    /** Dock tint alpha over the blurred backdrop (Krypton: 0.86, ours 10 points clearer). */
    public const val DOCK_FROST_ALPHA: Float = 0.76f

    /** Dock fill alpha where there is no backdrop to blur. */
    public const val DOCK_FALLBACK_ALPHA: Float = 0.84f

    /** The dock's cool hairline outline colour, at its alpha. */
    public val DOCK_OUTLINE: Color = Color(0xFF2C2F3A).copy(alpha = 0.58f)

    /** The open tab's highlight: translucent white over the obsidian. */
    public val DOCK_HIGHLIGHT: Color = Color.White.copy(alpha = 0.12f)

    /** Unlit tab/orb icon alpha over the obsidian glass. */
    public const val DOCK_UNLIT_ALPHA: Float = 0.70f

    // ---- Smoke (default frosted) look: numbers for the middle layer ----
    /** Smoke blur radius, in dp. */
    public const val SMOKE_BLUR: Float = 34f

    /** Smoke film alpha over the theme surface colour. */
    public const val SMOKE_TINT_ALPHA: Float = 0.62f

    /** Smoke grain strength (0 disables). */
    public const val SMOKE_NOISE: Float = 0.04f

    /** Smoke saturation lift applied to what's behind. */
    public const val SMOKE_SATURATION: Float = 1.1f

    // ---- Liquid look fallbacks (Haze/no-backdrop paths) ----
    /** Liquid film alpha where the backdrop lens is unavailable. */
    public const val LIQUID_TINT_ALPHA: Float = 0.30f

    /** Liquid blur radius where the backdrop lens is unavailable, in dp. */
    public const val LIQUID_BLUR: Float = 20f

    /** Liquid saturation lift where the backdrop lens is unavailable. */
    public const val LIQUID_SATURATION: Float = 2.0f

    /** Hairline edge alpha around every glass surface. */
    public const val EDGE_ALPHA: Float = 0.10f

    /** Hairline edge width around every glass surface. */
    public val EDGE_WIDTH: Dp = 0.75.dp

    /** Solid fallback fill when a surface has nothing to blur (Static mode). */
    public val SOLID_FILL: Color = Color(0xFF1C1C1E)

    /** Menu panel film alpha in Liquid mode (dims so text stays readable). */
    public const val MENU_FILM_ALPHA: Float = 0.42f
}

/**
 * The charcoal iOS panels use: the shared solid fill ([LiquidGlass.SOLID_FILL]),
 * kept under its old name for the dock and menus' Static fills.
 */
public val iosPanelFill: Color = LiquidGlass.SOLID_FILL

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
    val edge = MaterialTheme.colorScheme.onSurface.copy(alpha = LiquidGlass.EDGE_ALPHA)
    val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val liquid = mode == GlassMode.LIQUID
    val look = Glass.tokensFor(mode)
    val hazeScale = glassInputScale(with(androidx.compose.ui.platform.LocalDensity.current) { look.blur.toPx() })
    // A caller's own see-through tint wins; otherwise the look colours the glass.
    val colour = if (tint.alpha < 1f) tint else if (liquid) tint else smokeTint(tint, dark)
    if (backdrop != null && liquidGlassOn()) {
        // BitChord's material: what's behind is frosted at 8dp, lifted to 1.5
        // saturation, bent by a flat 24dp lens with its fringe and depth
        // shading, under a 0.4-alpha theme tint. Performance mode drops the
        // lens for a wider 16dp frost; tint, rim and shadow are the same.
        val performance = AppSettings.ui.collectAsState().value.glassPerformance
        val themeTint = if (MaterialTheme.colorScheme.surface.luminance() > 0.5f) Color(0xFFFAFAFA) else Color(0xFF121212)
        val film = liquidFilm ?: if (tint.alpha < 1f) tint else themeTint.copy(alpha = LiquidGlass.SURFACE_OPACITY)
        return this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                colorControls(saturation = 1f + 0.5f * LiquidGlass.VIBRANCY)
                blur((if (performance) LiquidGlass.FROST_BLUR else LiquidGlass.BLUR).dp.toPx())
                if (!performance && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val height = minOf(LiquidGlass.LENS_HEIGHT.dp.toPx(), LiquidGlass.LENS_MAX.dp.toPx())
                    val amount = minOf(LiquidGlass.LENS_AMOUNT.dp.toPx(), LiquidGlass.LENS_MAX.dp.toPx())
                    if (height > 0f && amount > 0f) {
                        lens(height, amount, depthEffect = LiquidGlass.DEPTH_EFFECT, chromaticAberration = LiquidGlass.CHROMATIC_ABERRATION)
                    }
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
        ).border(LiquidGlass.EDGE_WIDTH, edge, shape)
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
        ) {
            inputScale = HazeInputScale.Fixed(hazeScale)
        }
    }
    return filled.border(LiquidGlass.EDGE_WIDTH, edge, shape)
}

/**
 * The Haze style matching the glass layer being drawn, for surfaces that blur
 * with Haze instead of the backdrop: the dock's smoke in Dynamic blur,
 * Liquid's thinner film in Liquid. Tints and blur radius come from the same
 * [SMOKE_LOOK] / [LIQUID_LOOK] the glass modifier uses.
 */
@Composable
public fun glassHazeStyle(backgroundColor: Color = MaterialTheme.colorScheme.background): HazeStyle {
    val tokens = Glass.tokensFor(glassMode())
    val surface = MaterialTheme.colorScheme.surfaceContainerHigh
    val film = if (liquidGlassOn()) surface else smokeTint(surface, MaterialTheme.colorScheme.surface.luminance() <= 0.5f)
    return HazeStyle(
        backgroundColor = backgroundColor,
        tint = HazeTint(film.copy(alpha = tokens.tintAlpha)),
        blurRadius = tokens.blur,
        noiseFactor = tokens.noise,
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
    // Liquid Glass refracts the backdrop recording, so the page is captured
    // once: no haze source under it (the bar's frost takes its solid
    // gradient fallback there). Recording the same scrolling page twice —
    // once per system — was the detail pages' scroll cost.
    val liquid = liquidGlassOn()
    Box(modifier) {
        Box(
            Modifier.fillMaxSize()
                .then(if (sampled) Modifier.layerBackdrop(backdrop) else Modifier)
                // Inside the recording, so the glass never sees through to the sharp page.
                .background(MaterialTheme.colorScheme.background)
                .then(if (liquid) Modifier else Modifier.hazeSource(haze)),
            content = content,
        )
        CompositionLocalProvider(
            LocalHazeState provides haze.takeIf { mode != GlassMode.STATIC && !liquid },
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

/**
 * The numbers behind one glass layer: blur radius, film alpha, grain and
 * saturation lift. Exactly one set is live at a time, chosen by the
 * Appearance mode — the single place every glass surface (dock, menus,
 * buttons, panels) resolves its look from, via [Glass.tokensFor].
 */
internal data class GlassTokens(
    val blur: Dp,
    val tintAlpha: Float,
    val noise: Float,
    val saturation: Float,
)

/**
 * The app's one glass token resolver. [Modifier.glass], [glassHazeStyle],
 * the top-edge frost, menus and the dock all read their numbers from here,
 * picked by the Appearance mode in effect:
 *
 * - [GlassMode.LIQUID]: the lens figures in [LiquidGlass] (light blur,
 *   thin film, no grain, strong saturation lift).
 * - [GlassMode.DEFAULT]: dark smoked glass with deep contrast (heavy blur,
 *   strong film, a little grain).
 * - [GlassMode.STATIC]: no blur at all; surfaces are solid fills.
 *
 * Tune a layer once here (or in [LiquidGlass]) and every surface in that
 * layer moves with it.
 */
internal object Glass {
    fun tokensFor(mode: GlassMode): GlassTokens = when (mode) {
        GlassMode.LIQUID -> GlassTokens(
            blur = LiquidGlass.BLUR.dp,
            tintAlpha = LiquidGlass.LIQUID_TINT_ALPHA,
            noise = 0f,
            saturation = LiquidGlass.LIQUID_SATURATION,
        )
        GlassMode.DEFAULT -> GlassTokens(
            blur = LiquidGlass.SMOKE_BLUR.dp,
            tintAlpha = LiquidGlass.SMOKE_TINT_ALPHA,
            noise = LiquidGlass.SMOKE_NOISE,
            saturation = LiquidGlass.SMOKE_SATURATION,
        )
        GlassMode.STATIC -> GlassTokens(
            blur = 0.dp,
            tintAlpha = 1f,
            noise = 0f,
            saturation = 1f,
        )
    }
}

/** The colour smoke washes the glass with, from the surface [base]. */
internal fun smokeTint(base: Color, dark: Boolean): Color =
    // Smoke stays dark in both themes, a little lighter in the light one so it isn't a hole.
    if (dark) lerp(base, Color.Black, 0.65f) else lerp(base, Color(0xFF3A3A42), 0.3f)

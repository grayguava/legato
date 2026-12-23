package com.grayguava.legato.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.coroutineScope
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.legato.ui.components.LocalBackdrop
import com.grayguava.legato.ui.components.LiquidGlass
import com.grayguava.legato.settings.GlassMode
import com.grayguava.legato.ui.components.glass
import com.grayguava.legato.ui.components.darkenedBy
import com.grayguava.legato.ui.components.glassMode
import com.grayguava.legato.ui.components.liquidGlassOn
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** Room the chrome takes when shown, for content padding. Styled after
 * Krypton Player's floating capsule dock (64dp capsule, obsidian frost). */
public val CHROME_TAB_HEIGHT: Dp = 64.dp
public val CHROME_MINI_HEIGHT: Dp = 60.8.dp
/** Height of the one-row minimized dock. */
private val MINI_ROW = 56.dp

/** At this many tabs or fewer, the tabs' icons and names are a size up. */
private const val ROOMY_TABS = 3
/** Between the now-playing card and the dock, and between the dock and Search. */
private val CARD_GAP = 8.dp
private val SEARCH_GAP = 10.dp

internal val DOCK_SHAPE = RoundedCornerShape(50)
internal val LENS_SHAPE = RoundedCornerShape(50)
internal val DOCK_INSET = 8.dp

/** The chrome's own side padding, so the band can be centred on the screen. */
private val CHROME_SIDE = 12.dp

/**
 * How much of the screen's width the dock and the now-playing card take.
 * Both sit in a band of this share of the width, centred, and the rest of
 * the width is left to the page.
 */
private const val BAND_SHARE = 0.75f

// Krypton Player's floating capsule dock values (Mochy-calibrated): matte
// obsidian frost under cool hairline, white translucent highlight pill.
private val NAV_LEAD = spring<Float>(dampingRatio = 0.86f, stiffness = 760f)
private val NAV_TRAIL = spring<Float>(dampingRatio = 0.86f, stiffness = 390f)

/**
 * The band the chrome sits in: [BAND_SHARE] of the screen's width, centred.
 * [inner] is the width left over inside the chrome's own side padding.
 */
private class Band(val width: Dp, val left: Dp) {
    companion object {
        fun of(inner: Dp): Band {
            val band = (inner + CHROME_SIDE * 2) * BAND_SHARE
            return Band(band, (inner - band) / 2f)
        }
    }
}

/**
 * Tucks the dock away while content scrolls down and brings it back when it
 * scrolls up. Direction has to hold for [thresholdPx] before anything
 * changes, so a small wobble mid-scroll doesn't flicker it. Nothing is
 * consumed: the list keeps every pixel of its scroll. Only what the content
 * really scrolled counts, so a swipe on a page with nothing to scroll (or one
 * already at its end) leaves the dock as it is.
 */
public class ChromeScrollConnection(private val thresholdPx: Float) : NestedScrollConnection {
    public var inline: Boolean by mutableStateOf(false)
        private set
    private var accumulated = 0f

    /** Pages holding the dock out while they're shown; see [KeepChromeOut]. */
    internal var holds = 0

    public fun expand() {
        inline = false
        accumulated = 0f
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        if (holds > 0) return Offset.Zero
        val dy = consumed.y
        if (dy == 0f) return Offset.Zero
        if ((accumulated > 0 && dy < 0) || (accumulated < 0 && dy > 0)) accumulated = 0f
        accumulated += dy
        if (accumulated <= -thresholdPx && !inline) {
            inline = true
            accumulated = 0f
        } else if (accumulated >= thresholdPx && inline) {
            inline = false
            accumulated = 0f
        }
        return Offset.Zero
    }
}

/** The app's [ChromeScrollConnection], for pages that need the dock to stay put. */
public val LocalChromeScroll: ProvidableCompositionLocal<ChromeScrollConnection?> =
        androidx.compose.runtime.staticCompositionLocalOf<ChromeScrollConnection?> { null }

/**
 * Keeps the dock and the mini player out while the caller is shown, for a
 * page with its own controls stacked on them: scrolling it doesn't tuck
 * them away and leave those controls hanging over empty space.
 */
@Composable
public fun KeepChromeOut() {
    val chrome = LocalChromeScroll.current ?: return
    androidx.compose.runtime.DisposableEffect(chrome) {
        chrome.expand()
        chrome.holds++
        onDispose { chrome.holds-- }
    }
}

@Composable
public fun rememberChromeScroll(threshold: Dp = 48.dp): ChromeScrollConnection {
    val px = with(LocalDensity.current) { threshold.toPx() }
    return remember(px) { ChromeScrollConnection(px) }
}

/** A destination in the dock: its name, its outline icon, and the filled one shown while it's open. */
public class ChromeTab(public val label: String, public val icon: ImageVector, public val selectedIcon: ImageVector = icon)

/**
 * Legato's bottom chrome: the now-playing card over one dock that holds
 * every destination, Search included. The current destination is a filled
 * capsule in the accent colour with its name; the others are icons.
 *
 * While a page scrolls down the chrome gets out of the way, and scrolling
 * back up brings it back. One spring runs from open (0) to folded (1) that
 * every piece reads its size and place from, so a scroll that changes its
 * mind mid-way just turns it around. [reduceMotion] swaps the travel for a
 * short crossfade between the two ends.
 */
@Composable
public fun BottomChrome(
    inline: Boolean,
    tabs: List<ChromeTab>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    onExpand: () -> Unit,
    searchSelected: Boolean,
    onSearch: () -> Unit,
    mini: (@Composable (inline: Boolean, minimized: Boolean, modifier: Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = false,
) {
    val c = ChromeContent(tabs, selected, onSelect, onExpand, searchSelected, onSearch, mini, reduceMotion)
    val chrome: @Composable (Boolean, () -> Float, Modifier) -> Unit = { folded, progress, m ->
        MinimizeChrome(c, folded, progress, m)
    }
    if (reduceMotion) {
        AnimatedContent(
            inline,
            modifier,
            transitionSpec = {
                (fadeIn(tween(160)) togetherWith fadeOut(tween(120)))
                    .using(SizeTransform(clip = false) { _, _ -> tween(200, easing = FastOutSlowInEasing) })
            },
            contentAlignment = Alignment.BottomCenter,
            label = "chrome",
        ) { folded -> chrome(folded, { if (folded) 1f else 0f }, Modifier) }
        return
    }
    val progress = animateFloatAsState(
        if (inline) 1f else 0f,
        spring(dampingRatio = 0.86f, stiffness = 390f, visibilityThreshold = 0.001f),
        label = "dock",
    )
    chrome(inline, { progress.value }, modifier)
}

/** What every form of the chrome shows and does; see [BottomChrome]. */
private class ChromeContent(
    val tabs: List<ChromeTab>,
    val selected: Int?,
    val onSelect: (Int) -> Unit,
    val onExpand: () -> Unit,
    val searchSelected: Boolean,
    val onSearch: () -> Unit,
    val mini: (@Composable (inline: Boolean, minimized: Boolean, modifier: Modifier) -> Unit)?,
    /** Under reduced animation the lens stops wobbling. */
    val reducedLens: Boolean,
)

private fun lerp(a: Dp, b: Dp, t: Float): Dp = a + (b - a) * t
private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** The chrome's height at a given moment. Everything in it is placed from the bottom edge, which stays put. */
private fun Modifier.chromeHeight(progress: () -> Float, open: Dp, folded: Dp): Modifier =
    this.layout { measurable, constraints ->
        val h = lerp(open, folded, progress()).roundToPx().coerceAtLeast(0)
        val placeable = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
        layout(placeable.width, h) { placeable.place(0, 0) }
    }

/** A piece of the chrome at its size and place at a given moment, [bottom] up from the bottom edge. */
private fun Modifier.placed(progress: () -> Float, x: (Float) -> Dp, bottom: (Float) -> Dp, w: (Float) -> Dp, h: (Float) -> Dp): Modifier =
    this.layout { measurable, constraints ->
        val t = progress()
        val pw = w(t).roundToPx().coerceAtLeast(0)
        val ph = h(t).roundToPx().coerceAtLeast(0)
        val placeable = measurable.measure(Constraints.fixed(pw, ph))
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeable.place(x(t).roundToPx(), constraints.maxHeight - bottom(t).roundToPx() - ph)
        }
    }

/**
 * The dock, the way iOS 26's tab bar minimizes: nothing swaps.
 * The dock pill itself contracts toward its left end until it's a circle,
 * the open tab gliding to its middle while the others slip under the closing
 * edge, so the dock becomes the open tab's button. The now-playing card drops
 * into the space beside it and Search shrinks to match. Scrolling back up
 * runs it the other way.
 */
@Composable
private fun MinimizeChrome(c: ChromeContent, inline: Boolean, progress: () -> Float, modifier: Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = CHROME_SIDE)) {
        val width = maxWidth
        val band = Band.of(width)
        // The pill only holds the tab slots: 64dp per tab at a quarter wider,
        // plus the dock insets (180dp for two tabs). The mini player keeps
        // the full band width above it.
        val fullDock = CHROME_TAB_HEIGHT * 1.25f * c.tabs.size + DOCK_INSET * 2
        // Buttons as one centred group: pill, gap, search orb.
        val groupWidth = fullDock + SEARCH_GAP + CHROME_TAB_HEIGHT
        val groupLeft = band.left + (band.width - groupWidth) / 2f
        val openHeight = if (c.mini != null) CHROME_MINI_HEIGHT + CARD_GAP + CHROME_TAB_HEIGHT else CHROME_TAB_HEIGHT
        Box(Modifier.fillMaxWidth().chromeHeight(progress, openHeight, MINI_ROW)) {
            val row = { t: Float -> lerp(CHROME_TAB_HEIGHT, MINI_ROW, t) }
            c.mini?.invoke(
                false,
                inline,
                Modifier.placed(
                    progress,
                    x = { t -> band.left + lerp(0.dp, MINI_ROW + SEARCH_GAP, t) },
                    bottom = { t -> lerp(CHROME_TAB_HEIGHT + CARD_GAP, 0.dp, t) },
                    w = { t -> lerp(band.width, band.width - (MINI_ROW + SEARCH_GAP) * 2, t) },
                    h = { t -> lerp(CHROME_MINI_HEIGHT, MINI_ROW, t) },
                ),
            )
            // The dock, contracting to the left into a circle. Open it sits
            // centred with Search; folded it lands on the band's left edge
            // (the old minimized placement), Search on the right edge.
            DockPill(
                c, fullDock, inline, progress, anchor = MINI_ROW / 2,
                Modifier.placed(progress, x = { t -> lerp(groupLeft, band.left, t) }, bottom = { 0.dp }, w = { t -> lerp(fullDock, MINI_ROW, t) }, h = row),
            )
            SearchOrb(
                c.searchSelected,
                Modifier.placed(progress, x = { t -> lerp(groupLeft + fullDock + SEARCH_GAP, band.left + band.width - row(t), t) }, bottom = { 0.dp }, w = row, h = row),
            ) {
                c.onSearch()
            }
        }
    }
}

/**
 * The dock's glass pill with the tabs in it, at whatever size [modifier]
 * gives it. The tabs stay laid out at the open dock's width [full]; as
 * [fold] goes to 1 the pill's edges pass over them, the names fold away, the
 * other tabs fade, and the row slides so the open tab's middle lands
 * [anchor] in from the pill's start. While [folded], the pill as a whole
 * brings the dock back.
 */
@Composable
private fun DockPill(c: ChromeContent, full: Dp, folded: Boolean, fold: () -> Float, anchor: Dp, modifier: Modifier) {
    val ink = dockInk()
    val pill = DOCK_SHAPE
    val slot = (full - DOCK_INSET * 2) / c.tabs.size
    val shown = c.selected?.takeIf { it in c.tabs.indices }
    // The lens rests where it last was while Search is open, faded out.
    var resting by remember { mutableIntStateOf(shown ?: 0) }
    if (shown != null) resting = shown
    Box(
        modifier
            .dockShadow(pill)
            .glass(pill, tint = LiquidGlass.DOCK_BASE.copy(alpha = LiquidGlass.DOCK_FROST_ALPHA), solid = ink.fill)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)))
            .drawChromeOutline(pill)
            .clip(pill),
    ) {
        val (left, right) = rememberStretchingLens(resting, slot, c.reducedLens)
        val lensAlpha by animateFloatAsState(if (shown != null) 1f else 0f, tween(200), label = "lensAlpha")
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val inset = DOCK_INSET.roundToPx()
                    val w = (full - DOCK_INSET * 2).roundToPx()
                    val h = (constraints.maxHeight - inset * 2).coerceAtLeast(0)
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    // From the open tab's own place to [anchor].
                    val slide = (anchor - DOCK_INSET - slot * (resting + 0.5f)).toPx() * fold()
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(inset + slide.roundToInt(), inset) }
                },
        ) {
            Box(
                Modifier
                    .offset { IntOffset(left().roundToPx(), 0) }
                    .layout { measurable, constraints ->
                        val w = (right() - left()).roundToPx().coerceAtLeast(0)
                        val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                    }
                    .fillMaxHeight()
                    .graphicsLayer { alpha = lensAlpha * (1f - fold()).coerceIn(0f, 1f) }
                    .clip(LENS_SHAPE)
                    .background(LiquidGlass.DOCK_HIGHLIGHT),
            )
            Row(
                Modifier.fillMaxSize().navDragToSwitch(
                    tabCount = c.tabs.size,
                    selectedIndex = shown ?: -1,
                    reduced = c.reducedLens,
                    onPick = { index -> if (index in c.tabs.indices) c.onSelect(index) },
                ),
            ) {
                c.tabs.forEachIndexed { i, tab ->
                    DockItem(
                        tab,
                        i == shown,
                        Modifier
                            .width(slot)
                            .fillMaxHeight()
                            // The other tabs fade as the edge reaches them.
                            .graphicsLayer { if (i != resting) alpha = (1f - fold() * 1.6f).coerceIn(0f, 1f) },
                        collapse = fold,
                        roomy = c.tabs.size <= ROOMY_TABS,
                    ) {
                        c.onSelect(i)
                    }
                }
            }
        }
        if (folded) {
            Box(
                Modifier
                    .matchParentSize()
                    .clickable(onClickLabel = "Show navigation", onClick = c.onExpand)
                    .semantics { role = Role.Button },
            )
        }
    }
}

/** One destination: the icon, filled and lifted a little when open, over its name. */
@Composable
internal fun DockItem(tab: ChromeTab, selected: Boolean, modifier: Modifier, collapse: () -> Float = { 0f }, roomy: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.85f else 1f,
        spring<Float>(dampingRatio = 0.82f, stiffness = 460f, visibilityThreshold = 0.001f),
        label = "dockScale",
    )
    val lit by animateFloatAsState(
        if (selected) 1f else 0f,
        tween(200),
        label = "dockLit",
    )
    val ink = dockInk()
    val fg by animateColorAsState(
        if (selected) ink.on else ink.off,
        tween(200),
        label = "dockFg",
    )
    Column(
        modifier
            .clip(LENS_SHAPE)
            .clickable(interactionSource = interaction, indication = com.grayguava.legato.ui.components.FocusRing(LENS_SHAPE), onClick = onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
                this.contentDescription = tab.label
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                tab.icon,
                null,
                tint = fg,
                modifier = Modifier.size(22.dp).graphicsLayer {
                    alpha = LiquidGlass.DOCK_UNLIT_ALPHA * (1f - lit) * (1f - 0.04f * collapse())
                    val s = scale * (1f + 0.04f * collapse())
                    scaleX = s
                    scaleY = s
                },
            )
            Icon(
                tab.selectedIcon,
                null,
                tint = fg,
                modifier = Modifier.size(if (roomy) 24.dp else 22.dp).graphicsLayer {
                    alpha = lit
                    val s = scale * (1f + 0.04f * collapse())
                    scaleX = s
                    scaleY = s
                },
            )
        }
    }
}

/** Search on its own: an obsidian glass circle; while search is open it
 * gains the pill's translucent-white highlight instead of a solid fill. */
@Composable
internal fun SearchOrb(selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(dampingRatio = 0.5f, stiffness = 600f), label = "orbScale")
    val fill by animateColorAsState(if (selected) LiquidGlass.DOCK_HIGHLIGHT else Color.Transparent, spring(stiffness = 500f), label = "orbFill")
    val ink = dockInk()
    val fg by animateColorAsState(if (selected) Color.White else Color.White.copy(alpha = LiquidGlass.DOCK_UNLIT_ALPHA), label = "orbFg")
    Box(
        modifier
            .sizeIn(maxWidth = CHROME_TAB_HEIGHT, maxHeight = CHROME_TAB_HEIGHT)
            .aspectRatio(1f)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .dockShadow(CircleShape)
            .glass(CircleShape, tint = LiquidGlass.DOCK_BASE.copy(alpha = LiquidGlass.DOCK_FROST_ALPHA), solid = ink.fill)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)))
            .drawChromeOutline(CircleShape)
            .padding(DOCK_INSET)
            .clip(CircleShape)
            .background(fill)
            .clickable(interactionSource = interaction, indication = com.grayguava.legato.ui.components.FocusRing(CircleShape), onClick = onClick)
            .semantics { role = Role.Tab; this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Search, "Search", tint = fg, modifier = Modifier.size(22.dp))
    }
}

/** Krypton's cool hairline outline (1.5px stroke at 58% over obsidian), drawn inset by half its width. */
@Composable
internal fun Modifier.drawChromeOutline(shape: androidx.compose.ui.graphics.Shape): Modifier {
    // Material's outline is a slightly thick white border (classic monochrome); Liquid keeps the cool hairline.
    val material = glassMode() == GlassMode.MATERIAL
    val outline = if (material) Color.White.copy(alpha = LiquidGlass.MATERIAL_BORDER_ALPHA) else LiquidGlass.DOCK_OUTLINE
    val stroke = if (material) 2.5f else 1.5f
    return this.drawBehind {
        val half = stroke / 2f
        drawRoundRect(
            color = outline,
            topLeft = Offset(half, half),
            size = androidx.compose.ui.geometry.Size(
                width = (size.width - stroke).coerceAtLeast(0f),
                height = (size.height - stroke).coerceAtLeast(0f),
            ),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius((size.height / 2f - half).coerceAtLeast(0f)),
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
        )
    }
}

/** A hairline of light along the top edge, fading down, so the glass reads as lit from above. */
@Composable
internal fun Modifier.dockHighlight(shape: androidx.compose.ui.graphics.Shape): Modifier {
    val light = Color.White.copy(alpha = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) 0.22f else 0.6f)
    return this.border(1.dp, Brush.verticalGradient(listOf(light, light.copy(alpha = 0f), light.copy(alpha = 0f))), shape)
}

/**
 * What the dock draws in. Over Liquid Glass, as BitChord does it: white
 * icons and names on glass darkened a little, so they read over any colour
 * coming through, and the open tab on a dark see-through pill. Otherwise the
 * open tab is in the accent, on a soft lens of it. Material draws in
 * monochrome instead: container-gray fill, near-white ink, no accent.
 */
internal class DockInk(
    val on: Color, val off: Color, val search: Color,
    val lensTop: Color, val lensBottom: Color, val rimTop: Color, val rimBottom: Color,
    val film: Color?, val shade: androidx.compose.ui.graphics.Shadow?, val fill: Color,
)

@Composable
internal fun dockInk(): DockInk {
    val scheme = MaterialTheme.colorScheme
    val liquid = LocalBackdrop.current != null && liquidGlassOn()
    if (!liquid) {
        // Material dock is monochrome: near-white selected ink on the container gray, no accent.
        val material = glassMode() == GlassMode.MATERIAL
        val a = if (material) scheme.onSurface else scheme.primary
        // Over a glass dock with content showing through, the muted inactive tint
        // washes out and the icons vanish. Lift it toward white on a dark app, or
        // a strong ink on a light one, and give every glyph a faint shadow so it
        // reads over whatever colour is behind. A solid dock keeps the scheme tint.
        val overGlass = LocalBackdrop.current != null && liquidGlassOn()
        val dark = scheme.surface.luminance() <= 0.5f
        val off = when {
            !overGlass -> scheme.onSurfaceVariant
            dark -> Color.White.copy(alpha = 0.9f)
            else -> scheme.onSurface.copy(alpha = 0.82f)
        }
        val shade = if (overGlass) androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.3f), blurRadius = 5f) else null
        return DockInk(a, off, scheme.onSurface, a.copy(alpha = 0.24f), a.copy(alpha = 0.14f), a.copy(alpha = if (material) 0.54f else 0.45f), a.copy(alpha = if (material) 0.15f else 0.08f), null, shade, fill = if (material) scheme.surfaceContainer.darkenedBy(LiquidGlass.MATERIAL_GRAY_DARKEN) else LiquidGlass.DOCK_BASE.copy(alpha = LiquidGlass.DOCK_FALLBACK_ALPHA))
    }
    val dark = scheme.surface.luminance() <= 0.5f
    return DockInk(
        on = Color.White, off = Color.White.copy(alpha = LiquidGlass.DOCK_UNLIT_ALPHA), search = Color.White.copy(alpha = LiquidGlass.DOCK_UNLIT_ALPHA),
        lensTop = Color.Black.copy(alpha = 0.36f), lensBottom = Color.Black.copy(alpha = 0.28f),
        rimTop = Color.White.copy(alpha = 0.24f), rimBottom = Color.White.copy(alpha = 0.04f),
        film = Color.Black.copy(alpha = if (dark) 0.14f else 0.28f),
        fill = LiquidGlass.DOCK_BASE.copy(alpha = LiquidGlass.DOCK_FALLBACK_ALPHA),
        shade = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.35f), blurRadius = 6f),
    )
}

/** A soft drop shadow so the dock floats over the page. */
internal fun Modifier.dockShadow(shape: androidx.compose.ui.graphics.Shape): Modifier =
    shadow(18.dp, shape, clip = false, ambientColor = Color.Black.copy(alpha = 0.35f), spotColor = Color.Black.copy(alpha = 0.45f))

/**
 * Krypton's drag-to-switch: sliding sideways past touch slop drags the
 * pill with tick haptics as tabs are crossed, and release picks the
 * hovered tab. Presses without travel stay with the slots' own clicks.
 */
@Composable
private fun Modifier.navDragToSwitch(
    tabCount: Int,
    selectedIndex: Int,
    reduced: Boolean,
    onPick: (Int) -> Unit,
): Modifier {
    if (tabCount <= 0) return this
    val haptics = LocalHapticFeedback.current
    val viewConfiguration = LocalViewConfiguration.current
    val currentSelected = rememberUpdatedState(selectedIndex)
    val currentPick = rememberUpdatedState(onPick)
    val currentReduced = rememberUpdatedState(reduced)
    return this.pointerInput(tabCount, haptics) {
        coroutineScope {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val slotPx = size.width.toFloat() / tabCount
            if (slotPx <= 0f) return@awaitEachGesture
            fun tabAt(x: Float): Float = (x / slotPx - 0.5f).coerceIn(0f, (tabCount - 1).toFloat())
            var dragging = false
            var travel = 0f
            var x = down.position.x
            var hoveredTab = tabAt(x).roundToInt()
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                travel += change.positionChange().x
                x = change.position.x
                if (!dragging && kotlin.math.abs(travel) > viewConfiguration.touchSlop) {
                    dragging = true
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                if (dragging) {
                    change.consume()
                    val pos = tabAt(x)
                    val over = pos.roundToInt()
                    if (over != hoveredTab) {
                        hoveredTab = over
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    launch { LensDragState.dragTo(pos, currentReduced.value) }
                }
            }
            if (dragging) {
                val target = tabAt(x).roundToInt()
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                if (target == currentSelected.value) {
                    launch { LensDragState.dragTo(target.toFloat(), currentReduced.value) }
                }
                currentPick.value(target)
            }
        }
        }
    }
}

/** The live lens edges, so the dock row's drag gesture can pull the pill. */
internal object LensDragState {
    @Volatile private var left: Animatable<Float, *>? = null
    @Volatile private var right: Animatable<Float, *>? = null
    @Volatile private var slotValue: Float = 0f

    fun register(leftAnim: Animatable<Float, *>, rightAnim: Animatable<Float, *>, slot: Dp) {
        left = leftAnim
        right = rightAnim
        slotValue = slot.value
    }

    internal suspend fun dragTo(indexFloat: Float, reduced: Boolean) {
        val l = left ?: return
        val r = right ?: return
        val slot = slotValue
        if (slot <= 0f) return
        val toLeft = slot * indexFloat
        val toRight = slot * (indexFloat + 1f)
        val movingRight = toLeft > l.value
        val (lead, follow) = lensSprings(reduced)
        kotlinx.coroutines.coroutineScope {
            launch { l.animateTo(toLeft, if (movingRight) follow else lead) }
            r.animateTo(toRight, if (movingRight) lead else follow)
        }
    }
}

/**
 * The lens's two edges, which travel separately: the edge in the direction
 * of travel leads and the far edge follows, so the lens stretches toward the
 * new tab and settles into it rather than sliding over as one block. Both
 * are critically damped, so it never overshoots.
 */
@Composable
internal fun rememberStretchingLens(index: Int, slot: Dp, reduced: Boolean = false): Pair<() -> Dp, () -> Dp> {
    val left = remember { Animatable(slot.value * index) }
    val right = remember { Animatable(slot.value * (index + 1)) }
    LensDragState.register(left, right, slot)
    LaunchedEffect(index, slot) {
        val toLeft = slot.value * index
        val toRight = slot.value * (index + 1)
        val movingRight = toLeft > left.value
        val (lead, follow) = lensSprings(reduced)
        launch { left.animateTo(toLeft, if (movingRight) follow else lead) }
        launch { right.animateTo(toRight, if (movingRight) lead else follow) }
    }
    return ({ left.value.dp } to { right.value.dp })
}

/** The springs for the lens's leading and trailing edges. */
internal fun lensSprings(reduced: Boolean): Pair<SpringSpec<Float>, SpringSpec<Float>> =
    if (reduced) {
        // No overshoot, so the lens never wobbles.
        spring<Float>(dampingRatio = 1f, stiffness = 520f) to spring(dampingRatio = 1f, stiffness = 170f)
    } else {
        // Krypton/Mochy asymmetric highlight: lead edge 0.86/760, trail 0.86/390.
        NAV_LEAD to NAV_TRAIL
    }

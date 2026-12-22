package com.grayguava.legato.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.grayguava.legato.settings.AppSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Lets what's inside a [FloatingCard] close it with its exit motion. */
public class FloatingCardScope internal constructor(private val closeWith: (after: (() -> Unit)?) -> Unit) {
    /** Plays the card out, then calls [after], or the card's own dismiss without one. */
    public fun close(after: (() -> Unit)? = null): Unit = closeWith(after)
}

public val LocalFloatingCard: ProvidableCompositionLocal<FloatingCardScope?> =
        compositionLocalOf<FloatingCardScope?> { null }

/**
 * The alert panel behind [FloatingDialog]: a rounded card in the middle of
 * the screen over a frosted blur, iOS's 270dp width, 14dp corners, materials
 * and hairline. No grab handle or drag: an outside tap or back closes it.
 * [actions] sit in a row along the bottom, under a hairline.
 */
@Composable
private fun FloatingCard(
    onDismiss: () -> Unit,
    dismissible: Boolean = true,
    actions: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val ui by AppSettings.ui.collectAsState()
    val still = ui.reduceAnimation
    val scope = rememberCoroutineScope()
    val dismiss by rememberUpdatedState(onDismiss)
    var open by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    val card = remember {
        FloatingCardScope { after ->
            if (!closing) {
                closing = true
                scope.launch {
                    open = false
                    if (!still) delay(EXIT_MS)
                    (after ?: dismiss)()
                    // Still here a moment later: whoever owns the popup kept it
                    // open (a download running, say), so it comes back.
                    delay(KEPT_MS)
                    closing = false
                    open = true
                }
            }
        }
    }

    // Where the card was opened from: the frost behind keeps the opener in sight.
    val opener = LocalView.current
    Dialog(
        onDismissRequest = { if (dismissible) card.close() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = dismissible,
            dismissOnClickOutside = dismissible,
        ),
    ) {
        // The screen behind frosted by the app itself; the window's blur only where that can't be done.
        val blurring = blurOn()
        var frost by remember { mutableStateOf(if (!blurring) Frost.FAILED else Frost.PENDING) }
        val windowFrost = FrostBehind(enabled = blurring, standIn = frost != Frost.FAILED)
        val frosted = windowFrost || frost == Frost.READY
        val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
        val iosFill = if (dark) Color(0xFF1C1C1E).copy(alpha = if (frosted) 0.72f else 0.96f)
                      else Color(0xFFF2F2F2).copy(alpha = if (frosted) 0.78f else 0.98f)
        val shown by animateFloatAsState(
            if (open) 1f else 0f,
            // No bounce: a card that overshoots its place and comes back reads as a shudder.
            if (still) snap() else if (open) spring(dampingRatio = 1f, stiffness = 300f) else tween(EXIT_MS.toInt()),
            label = "card",
        )
        if (frost != Frost.FAILED) {
            val got = ScreenFrost(shown = { shown }, over = opener)
            LaunchedEffect(got) { frost = got }
        }
        // The card appears once the blur behind it is ready (or has failed), and the first frame
        // is laid out: appearing while the blur was still being made, its glass changed from nearly
        // solid to clear partway up, and the first frames, busy building the menu, were dropped.
        LaunchedEffect(Unit) {
            androidx.compose.runtime.withFrameNanos { }
            kotlinx.coroutines.withTimeoutOrNull(FROST_WAIT_MS) {
                androidx.compose.runtime.snapshotFlow { frost != Frost.PENDING }.first { it }
            }
            open = true
        }
        // A dialog's content sits outside the app's Surface, so it needs its own text colour.
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface, LocalFloatingCard provides card) {
            BoxWithConstraints(
                Modifier.fillMaxSize().pointerInput(dismissible) { detectTapGestures { if (dismissible) card.close() } },
                contentAlignment = Alignment.Center,
            ) {
                val shape = RoundedCornerShape(14.dp)

                Column(
                    Modifier
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .imePadding()
                        .width(270.dp)
                        .graphicsLayer {
                            // The panel scales in place from a touch oversize.
                            val s = 1.08f - 0.08f * shown
                            scaleX = s
                            scaleY = s
                            alpha = shown.coerceIn(0f, 1f)
                        }
                        // No drop shadow under glass, whichever blur is behind it: Android
                        // draws the shadow under the whole card, a little lower and inset,
                        // and through the glass its edges read as a box inside the card.
                        // Only the solid card, with no blur at all, gets one.
                        .then(
                            if (frost != Frost.FAILED || frosted) Modifier
                            else Modifier.shadow(18.dp, shape, ambientColor = MaterialTheme.colorScheme.scrim, spotColor = MaterialTheme.colorScheme.scrim),
                        )
                        .clip(shape)
                        .background(iosFill)
                        // Taps on the card stay on the card.
                        .pointerInput(Unit) { detectTapGestures { } },
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Spacer(Modifier.size(4.dp))
                    }
                    // The body rises in just behind the card, on the card's own clock, so the
                    // two never pull against each other.
                    Column(
                        Modifier.weight(1f, fill = false).fillMaxWidth().graphicsLayer {
                            val rise = ((shown - 0.2f) / 0.8f).coerceIn(0f, 1f)
                            alpha = rise
                            translationY = (1f - rise) * 16.dp.toPx()
                        },
                        content = content,
                    )
                    Box(
                        Modifier.fillMaxWidth().height(0.5.dp)
                            .background(if (dark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.14f)),
                    )
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions,
                    )
                }
            }
        }
    }
}

/**
 * The app's alert: iOS's alert panel, with AlertDialog's slots so a dialog
 * moves over by changing its name. No grab handle or drag: an outside tap
 * closes it. Title, message and buttons take iOS's type and hairlines, and
 * the confirm button reads as the preferred action.
 */
@Composable
public fun FloatingDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    /** A full-width flat action row between the text and the side-by-side buttons, under its own hairline. */
    stackedButton: (@Composable () -> Unit)? = null,
    properties: DialogProperties = DialogProperties(),
) {
    val dark = MaterialTheme.colorScheme.surface.luminance() <= 0.5f
    val hairline = if (dark) Color.White.copy(alpha = 0.18f) else Color.Black.copy(alpha = 0.14f)
    CompositionLocalProvider(LocalIosAlert provides true) {
        FloatingCard(
            onDismiss = onDismissRequest,
            dismissible = properties.dismissOnClickOutside || properties.dismissOnBackPress,
            actions = {
                if (dismissButton != null) {
                    Box(Modifier.weight(1f)) { CompositionLocalProvider(LocalSheetTone provides SheetTone.Neutral) { dismissButton() } }
                    Box(Modifier.width(0.5.dp).height(44.dp).background(hairline))
                }
                Box(Modifier.weight(1f)) { CompositionLocalProvider(LocalSheetTone provides SheetTone.Primary) { confirmButton() } }
            },
        ) {
            Column(
                modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (title != null) {
                    Box(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProvideTextStyle(
                            TextStyle(
                                fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface,
                            ),
                        ) { title() }
                    }
                    // The header always closes with the same hairline the buttons open with.
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(hairline))
                }
                if (text != null) {
                    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)) {
                        ProvideTextStyle(
                            TextStyle(
                                fontSize = 13.sp, lineHeight = 18.sp,
                                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f),
                            ),
                        ) {
                            Box(
                                Modifier.fillMaxWidth().padding(
                                    start = 16.dp, end = 16.dp,
                                    top = if (title != null) 14.dp else 19.dp,
                                    bottom = 19.dp,
                                ),
                                contentAlignment = Alignment.TopCenter,
                            ) { text() }
                        }
                    }
                }
                if (stackedButton != null) {
                    Box(Modifier.fillMaxWidth().height(0.5.dp).background(hairline))
                    stackedButton()
                }
            }
        }
    }
}

public enum class SheetTone { Primary, Neutral, Danger }

/** Which look a [SheetButton] takes when it isn't told: set by the slot it sits in. */
public val LocalSheetTone: ProvidableCompositionLocal<SheetTone> = compositionLocalOf { SheetTone.Neutral }

/** Set inside [FloatingDialog]: its buttons draw as iOS alert actions, not pills. */
internal val LocalIosAlert: ProvidableCompositionLocal<Boolean> = compositionLocalOf { false }

/**
 * A pill button for popups. Filled in the accent for the main action,
 * a soft fill for the rest, red for [SheetTone.Danger]. With [closes] it
 * plays the popup out first and then runs [onClick]; with [loading] it
 * shows a spinner by its label.
 */
@Composable
public fun SheetButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tone: SheetTone = LocalSheetTone.current,
    closes: Boolean = false,
    icon: ImageVector? = null,
    loading: Boolean = false,
    /** Outline only: a hairline border, no fill, like the secondary action. */
    outlined: Boolean = false,
) {
    val card = LocalFloatingCard.current
    val scheme = MaterialTheme.colorScheme
    if (LocalIosAlert.current) {
        // iOS alert action: plain tinted text on the panel, dimming where pressed.
        // Monochrome actions: ink for the ordinary ones, the theme's red for destructive.
        val tint = if (tone == SheetTone.Danger) scheme.error else scheme.onSurface
        val alertInteraction = remember { MutableInteractionSource() }
        val alertPressed by alertInteraction.collectIsPressedAsState()
        Row(
            modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .background(if (alertPressed) scheme.onSurface.copy(alpha = 0.06f) else Color.Transparent)
                .clickable(interactionSource = alertInteraction, indication = null, enabled = enabled, role = Role.Button) {
                    if (closes && card != null) card.close(onClick) else onClick()
                }
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), color = tint, strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text,
                color = tint.copy(alpha = if (enabled || loading) 1f else 0.35f),
                fontSize = 17.sp,
                lineHeight = 22.sp,
                fontWeight = if (tone == SheetTone.Primary) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.95f else 1f, spring(dampingRatio = 0.55f, stiffness = 700f), label = "press")
    // Liquid glass: the button is a thin tinted film with a bright rim, not a
    // solid pill. Colour comes from the ink, so Danger reads as red text on glass.
    val liquid = liquidGlassOn()
    val (fill, ink) = when (tone) {
        SheetTone.Primary -> if (liquid) scheme.primary.copy(alpha = 0.26f) to scheme.primary else scheme.primary to scheme.onPrimary
        SheetTone.Danger -> if (liquid) scheme.error.copy(alpha = 0.22f) to scheme.error else scheme.error to scheme.onError
        SheetTone.Neutral -> scheme.onSurface.copy(alpha = if (liquid) 0.10f else 0.08f) to scheme.onSurface
    }
    Row(
        modifier
            .fillMaxWidth()
            // Outlined sits 15% under the filled pill: 42dp against 50dp.
            .heightIn(min = if (outlined) 42.dp else 50.dp)
            .graphicsLayer {
                scaleX = press
                scaleY = press
                alpha = if (enabled || loading) 1f else 0.4f
            }
            .clip(CircleShape)
            .background(
                if (outlined) (if (pressed) scheme.onSurface.copy(alpha = 0.08f) else Color.Transparent) else fill,
            )
            .then(
                if (outlined) {
                    Modifier.border(0.5.dp, ink, CircleShape)
                } else if (liquid) {
                    Modifier.border(
                        1.dp,
                        Brush.linearGradient(
                            0f to Color.White.copy(alpha = 0.5f),
                            0.5f to Color.White.copy(alpha = 0.12f),
                            1f to Color.White.copy(alpha = 0.4f),
                        ),
                        CircleShape,
                    )
                } else Modifier,
            )
            .clickable(interactionSource = interaction, indication = FocusRing(CircleShape), enabled = enabled, role = Role.Button) {
                if (closes && card != null) card.close(onClick) else onClick()
            }
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = ink, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, null, Modifier.size(18.dp), tint = ink)
            Spacer(Modifier.width(8.dp))
        }
        Text(text, color = ink, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Frosts what's behind the dialog's window where the phone allows it; dims it
 * either way. Returns whether the blur is on right now: the system can turn
 * cross-window blur off (battery saver, some animations off) and back on.
 */
@Composable
public fun FrostBehind(
    enabled: Boolean,
    /** True while [ScreenFrost] frosts the screen itself: the window is left alone. */
    standIn: Boolean = false,
): Boolean {
    val view = LocalView.current
    val density = LocalDensity.current
    var blurring by remember { mutableStateOf(false) }
    DisposableEffect(view, enabled, standIn) {
        val window = (view.parent as? DialogWindowProvider)?.window?.takeIf { !standIn }
        var listener: java.util.function.Consumer<Boolean>? = null
        if (standIn) blurring = false
        if (window != null) {
            window.setDimAmount(if (enabled) 0.35f else 0.55f)
            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val radius = with(density) { 36.dp.roundToPx() }
                val apply = java.util.function.Consumer<Boolean> { on ->
                    blurring = on
                    // Lighter dim over a blur, so the colours behind still come through the card.
                    window.setDimAmount(if (on) 0.22f else 0.35f)
                    if (on) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        window.attributes = window.attributes.apply { blurBehindRadius = radius }
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    }
                }
                apply.accept(window.windowManager.isCrossWindowBlurEnabled)
                window.windowManager.addCrossWindowBlurEnabledListener(apply)
                listener = apply
            }
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) listener?.let { window?.windowManager?.removeCrossWindowBlurEnabledListener(it) }
        }
    }
    return blurring
}

private const val EXIT_MS = 240L
private const val KEPT_MS = 120L
/** The longest a card waits for the blur behind it before rising without it. */
private const val FROST_WAIT_MS = 180L

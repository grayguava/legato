package com.grayguava.legato.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import com.grayguava.legato.ui.icons.SfIcons

/** Small gray uppercase label above a group. */
@Composable
public fun GroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 28.dp, end = 28.dp, top = 28.dp, bottom = 10.dp),
    )
}

/** A rounded card holding rows, with hairline dividers between them. */
@Composable
public fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    // The card itself is the page colour, so it disappears into the page and
    // the rows and their dividers stand on it alone.
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(7.dp))
            .background(MaterialTheme.colorScheme.background),
        content = content,
    )
}

@Composable
public fun RowDivider(start: Dp = 69.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = start),
        thickness = 0.75.dp,
        color = MaterialTheme.colorScheme.outlineVariant,
    )
}

/**
 * One setting: optional icon, title, summary, and whatever sits on the
 * right (a switch, a value and chevron, nothing).
 */
@Composable
public fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    below: (@Composable ColumnScope.() -> Unit)? = null,
    /** Shown where the icon would be; an avatar, say. Takes the icon's place when set. */
    leading: (@Composable () -> Unit)? = null,
    /** Still being worked on: marked with a small "Beta" tag after the title. */
    beta: Boolean = false,
    /** Overrides the title's colour; a destructive row paints it red. */
    titleColor: Color? = null,
    /** Room between the leading slot and the text; account rows that show more of it set their own. */
    leadingGap: Dp = 26.dp,
    /** Where the below-content starts; a table that needs the width passes 0.dp. */
    belowStart: Dp? = null,
) {
    val alpha = if (enabled) 1f else 0.45f
    Column(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading != null) {
                leading()
                Box(Modifier.width(leadingGap))
            } else if (icon != null) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha), modifier = Modifier.size(23.dp))
                Box(Modifier.width(26.dp))
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal, color = titleColor ?: MaterialTheme.colorScheme.onSurface.copy(alpha = alpha), modifier = Modifier.weight(1f, fill = false))
                    if (beta) BetaTag(Modifier.padding(start = 8.dp))
                }
                if (!summary.isNullOrBlank()) {
                    Text(
                        summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (trailing != null) {
                Box(Modifier.padding(start = 12.dp)) { trailing() }
            }
        }
        if (below != null) {
            Column(Modifier.padding(start = belowStart ?: if (icon != null || leading != null) 52.dp else 0.dp, top = 12.dp), content = below)
        }
    }
}

@Composable
public fun ToggleRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    summary: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    beta: Boolean = false,
) {
    SettingRow(title, summary = summary, icon = icon, enabled = enabled, beta = beta, onClick = { onChange(!checked) }, trailing = {
        AppSwitch(checked, onChange, enabled)
    })
}

@Composable
public fun NavRow(title: String, onClick: () -> Unit, summary: String? = null, icon: ImageVector? = null, value: String? = null, leading: (@Composable () -> Unit)? = null, titleColor: Color? = null) {
    SettingRow(title, summary = summary, icon = icon, onClick = onClick, leading = leading, titleColor = titleColor, trailing = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (value != null) {
                Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    })
}

/** The small "Beta" tag on a setting that still has rough edges. */
@Composable
public fun BetaTag(modifier: Modifier = Modifier) {
    Text(
        "Beta",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = modifier
            .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f), RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

/** The app's switch: iOS geometry, Liquid Glass when that's on, a flat knob otherwise. */
@Composable
public fun AppSwitch(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    LiquidSwitch(checked, onChange, enabled)
}

/**
 * A segmented choice in iOS's clothes: a grey track, a light raised pill, hairline
 * separators between the rest, and no bounce as the choice moves. 40dp stays the
 * touch target; iOS's 32pt control would be too short to tap here.
 *
 * Segments scale with the room they are given, the way BitChord's do: equal
 * shares while every label fits its share, each label's natural width plus an
 * equal share of the leftover while they fit together, and past that their
 * natural widths in a sideways scroll (faded at the edge that has more beyond
 * it), with the selection scrolled into view. Air around labels (18dp, down
 * to 8dp in a narrow popup) is spent before scrolling starts, so labels
 * themselves fit instead of the last segment being cut off.
 */
@Composable
public fun <T> PillSegmented(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    if (options.isEmpty()) return
    val c = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    val measurer = rememberTextMeasurer()
    val texts = options.map(label)
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(40.dp)
            // A pill: the corners take half the height, so the track and the
            // chosen segment read as one capsule.
            .clip(CircleShape)
            .background(c.surfaceContainer)
            .padding(3.dp),
    ) {
        val index = options.indexOf(selected).coerceAtLeast(0)
        val room = constraints.maxWidth.toFloat()
        val labelWidths = remember(texts, style, measurer, density) {
            texts.map { measurer.measure(it, style, maxLines = 1, softWrap = false).size.width.toFloat() }
        }
        // Air around labels is spent before scrolling starts: 18dp while there
        // is room, squeezed toward 8dp in a narrow popup, so labels themselves
        // fit instead of the last segment being cut off.
        val maxPad = with(density) { 18.dp.toPx() }
        val labelsTotal = labelWidths.sum()
        val labelPad = when {
            labelsTotal + maxPad * 2f * options.size <= room -> maxPad
            else -> ((room - labelsTotal) / (2f * options.size)).coerceIn(with(density) { 8.dp.toPx() }, maxPad)
        }
        val natural = labelWidths.map { it + labelPad * 2f }
        val needed = natural.sum()
        val scrolls = needed > room
        val widths = when {
            scrolls -> natural
            natural.max() * options.size <= room -> List(options.size) { room / options.size }
            else -> natural.map { it + (room - needed) / options.size }
        }
        val starts = widths.runningFold(0f) { acc, w -> acc + w }
        val x by animateFloatAsState(starts[index], spring(dampingRatio = 1f, stiffness = 500f), label = "pillX")
        val w by animateFloatAsState(widths[index], spring(dampingRatio = 1f, stiffness = 500f), label = "pillW")
        // Between segments, except beside the pill, where iOS drops them.
        options.indices.drop(1).forEach { i ->
            val beside = i == index || i - 1 == index
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset((starts[i] - with(density) { 0.25.dp.toPx() }).roundToInt(), 0) }
                    .width(0.5.dp)
                    .fillMaxHeight(0.54f)
                    .alpha(if (beside) 0f else 1f)
                    .background(c.onSurface.copy(alpha = 0.10f)),
            )
        }
        Box(
            Modifier
                .offset { IntOffset(x.roundToInt(), 0) }
                .width(with(density) { w.toDp() })
                .fillMaxHeight()
                .clip(CircleShape)
                .background(c.onSurface.copy(alpha = 0.18f)),
        )
        val scroll = rememberScrollState()
        LaunchedEffect(index, scrolls) {
            if (!scrolls) return@LaunchedEffect
            val max = snapshotFlow { scroll.maxValue }.first { it > 0 }
            val centred = (starts[index] + widths[index] / 2f - room / 2f).roundToInt().coerceIn(0, max)
            scroll.animateScrollTo(centred)
        }
        Row(
            Modifier
                .fillMaxHeight()
                .then(if (scrolls) Modifier.horizontalScroll(scroll) else Modifier)
                .selectableGroup(),
        ) {
            options.forEachIndexed { i, option ->
                val color by animateColorAsState(if (i == index) c.onSurface else c.onSurfaceVariant, label = "pillText")
                Box(
                    Modifier
                        .width(with(density) { widths[i].toDp() })
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(selected = i == index, role = Role.RadioButton) { onSelect(option) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        texts[i],
                        color = color,
                        style = style,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
        if (scrolls) {
            val fadePx = with(density) { 28.dp.toPx() }
            val startAlpha = (scroll.value / fadePx).coerceIn(0f, 1f)
            val endAlpha = ((scroll.maxValue - scroll.value) / fadePx).coerceIn(0f, 1f)
            if (startAlpha > 0f) {
                Box(
                    Modifier
                        .align(Alignment.CenterStart)
                        .width(28.dp)
                        .fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(c.surfaceContainer.copy(alpha = startAlpha), Color.Transparent))),
                )
            }
            if (endAlpha > 0f) {
                Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .width(28.dp)
                        .fillMaxHeight()
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, c.surfaceContainer.copy(alpha = endAlpha)))),
                )
            }
        }
    }
}

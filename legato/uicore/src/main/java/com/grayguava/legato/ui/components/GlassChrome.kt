package com.grayguava.legato.ui.components

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.icons.SfIcons
import dev.chrisbanes.haze.HazeInputScale
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.hazeEffect

/**
 * A strip under the status bar where pages blur and fade out as they scroll
 * beneath it, strongest at the top edge and gone 33.6dp below the bar. With
 * blur reduced it's only the fade. Draws nothing when the setting is off.
 */
@Composable
public fun TopEdgeFrost(modifier: Modifier = Modifier) {
    EdgeFrost(modifier, bottom = false)
}

/**
 * The same frost along the bottom edge, strongest at the navigation bar and
 * gone 33.6dp above it, so pages fade out behind the dock the way they do
 * under the status bar. Draws nothing when the setting is off.
 */
@Composable
public fun BottomEdgeFrost(modifier: Modifier = Modifier) {
    EdgeFrost(modifier, bottom = true)
}

@Composable
private fun EdgeFrost(modifier: Modifier, bottom: Boolean) {
    val ui by AppSettings.ui.collectAsState()
    if (!ui.frostedTopEdge) return
    val blurring = blurOn()
    val haze = LocalHazeState.current
    val page = MaterialTheme.colorScheme.background
    val liquid = LocalBackdrop.current != null && liquidGlassOn()
    val blur = Glass.tokensFor(glassMode()).blur * 1.2f
    val frostScale = glassInputScale(with(androidx.compose.ui.platform.LocalDensity.current) { blur.toPx() })
    val height = if (bottom) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 33.6.dp
    } else {
        WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 33.6.dp
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .then(
                if (haze == null || !blurring) Modifier else Modifier.hazeEffect(haze) {
                    backgroundColor = page
                    tints = emptyList()
                    blurRadius = blur
                    noiseFactor = 0f
                    inputScale = HazeInputScale.Fixed(frostScale)
                    progressive = if (bottom) {
                        HazeProgressive.verticalGradient(easing = EaseOutCubic, startIntensity = 0f, endIntensity = 1f)
                    } else {
                        HazeProgressive.verticalGradient(easing = EaseOutCubic, startIntensity = 1f, endIntensity = 0f)
                    }
                },
            )
            .background(
                if (bottom) {
                    Brush.verticalGradient(0f to page.copy(alpha = 0f), 0.45f to page.copy(alpha = 0.3f), 1f to page.copy(alpha = 0.72f))
                } else {
                    Brush.verticalGradient(0f to page.copy(alpha = 0.72f), 0.55f to page.copy(alpha = 0.3f), 1f to page.copy(alpha = 0f))
                },
            ),
    )
}

/** A round glass button holding one icon, as used for back, menu and search. */
@Composable
public fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    content: (@Composable () -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier.size(size).glass(CircleShape),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (content != null) content() else Icon(icon, contentDescription, Modifier.size(size * 0.46f))
        }
    }
}

/** The back button: chevron.left in a perfect glass circle, like the other glass buttons. */
@Composable
public fun GlassBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .size(48.dp)
            .glass(CircleShape),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(SfIcons.ChevronLeft, "Back", Modifier.size(22.dp))
        }
    }
}

/** A page's top: optional glass back button and a large title. Draws under the status bar inset. */
@Composable
public fun PageHeader(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: (@Composable () -> Unit)? = null,
    /** Keep the title in the top row, level with [actions], instead of under them. */
    inlineTitle: Boolean = false,
    /** A fifth smaller and 15% nearer the content, for the mood pages. */
    compact: Boolean = false,
) {
    val titleStyle = if (compact) {
        val base = MaterialTheme.typography.displaySmall
        base.copy(
            fontSize = (base.fontSize.value * 0.8f).sp,
            lineHeight = (base.lineHeight.value * 0.8f).sp,
        )
    } else {
        MaterialTheme.typography.displaySmall
    }
    Column(
        Modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 8.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) GlassBackButton(onBack)
            if (inlineTitle) {
                Text(
                    title,
                    Modifier.weight(1f).padding(start = if (onBack != null) 12.dp else 0.dp),
                    style = titleStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Box(Modifier.weight(1f))
            }
            actions?.invoke()
        }
        if (!inlineTitle) {
            Text(
                title,
                style = titleStyle,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = if (compact) 6.8.dp else 8.dp),
            )
        }
    }
}

package com.grayguava.legato.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.settings.GlassTuning
import com.grayguava.legato.ui.components.AppSwitch
import com.grayguava.legato.ui.components.GlassBackground
import com.grayguava.legato.ui.components.GroupCard
import com.grayguava.legato.ui.components.GroupLabel
import com.grayguava.legato.ui.components.RowDivider
import com.grayguava.legato.ui.components.SettingRow
import com.grayguava.legato.ui.components.ToggleRow
import com.grayguava.legato.ui.components.glass
import com.grayguava.legato.ui.icons.SfIcons
import kotlin.math.roundToInt

/**
 * The material itself, tunable: frost, colour lift, the bend at the rim and
 * the fringe it throws. The sample at the top is real glass over a patterned
 * wash, so every change shows before it reaches the rest of the app.
 */
@Composable
internal fun GlassSettingsPage() {
    val ui by AppSettings.ui.collectAsState()
    val tune = ui.glass

    fun save(block: (GlassTuning) -> GlassTuning) = AppSettings.updateUi { it.copy(glass = block(it.glass)) }

    Column(Modifier.fillMaxWidth()) {
        Text(
            "The sample is live: what you set here is how the app's glass looks. Apple's own figures are the defaults.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
        )
        GlassDemo(
            Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(248.dp),
        )
        GroupLabel("Material")
        GroupCard {
            SettingRow(
                "Frost",
                summary = "Blurs ${tune.blur.roundToInt()} dp of what's behind; 0 keeps it sharp, 20 smears it",
                icon = SfIcons.DropHalf,
                below = {
                    LiquidSlider(
                        value = tune.blur,
                        onValueChange = { v -> save { it.copy(blur = v) } },
                        valueRange = 0f..20f,
                        snap = 1f,
                    )
                },
            )
            RowDivider()
            SettingRow(
                "Vibrancy",
                summary = "Colour lift; ${"%.2f".format(tune.vibrancy)}x richer, 1 leaves it alone",
                icon = SfIcons.Palette,
                below = {
                    LiquidSlider(
                        value = tune.vibrancy,
                        onValueChange = { v -> save { it.copy(vibrancy = v) } },
                        valueRange = 1f..2.5f,
                        snap = 0.05f,
                    )
                },
            )
        }
        GroupLabel("Bend")
        GroupCard {
            SettingRow(
                "Lens depth",
                summary = "Bends ${(tune.lens * 100).roundToInt()}% of the short side in from the rim",
                icon = SfIcons.Sparkles,
                below = {
                    LiquidSlider(
                        value = tune.lens,
                        onValueChange = { v -> save { it.copy(lens = v) } },
                        valueRange = 0f..0.6f,
                        snap = 0.05f,
                    )
                },
            )
            RowDivider()
            SettingRow(
                "Refraction",
                summary = "How hard the rim pulls; ${"%.1f".format(tune.refraction)}x the lens depth",
                icon = SfIcons.Gradient,
                below = {
                    LiquidSlider(
                        value = tune.refraction,
                        onValueChange = { v -> save { it.copy(refraction = v) } },
                        valueRange = 0f..4f,
                        snap = 0.1f,
                    )
                },
            )
            RowDivider()
            ToggleRow(
                "Colour fringe",
                tune.chromaticAberration,
                { v -> save { it.copy(chromaticAberration = v) } },
                summary = "Splits the bent light into a rainbow edge, like real glass",
                icon = SfIcons.Sparkles,
            )
            RowDivider()
            ToggleRow(
                "Depth shading",
                tune.depthEffect,
                { v -> save { it.copy(depthEffect = v) } },
                summary = "Shades the bend as if the glass were thicker",
                icon = SfIcons.Gradient,
            )
        }
        Spacer(Modifier.height(16.dp))
        GroupCard {
            SettingRow(
                "Reset to defaults",
                summary = "Apple's figures: 6 dp frost, 1.5x lift, 0.30 lens, 2.07 pull, fringe on",
                icon = SfIcons.Restart,
                enabled = tune != GlassTuning(),
                onClick = { AppSettings.updateUi { it.copy(glass = GlassTuning()) } },
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * One glass card over a patterned wash, holding three rows of controls with no
 * words in them: transport buttons, a tab capsule with an add button, then a
 * switch, a slider and a menu button.
 */
@Composable
private fun GlassDemo(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    var playing by remember { mutableStateOf(true) }
    var liked by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    var level by remember { mutableFloatStateOf(0.55f) }
    var enabled by remember { mutableStateOf(true) }
    val tabs = listOf(Icons.Rounded.Home, Icons.Rounded.Search, Icons.Rounded.LibraryMusic)

    Box(modifier.clip(shape)) {
        GlassBackground(background = { DemoBackdrop() }) {
            Box(Modifier.fillMaxSize().padding(14.dp)) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .glass(RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        GlassCircle(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, 56.dp) {
                            playing = !playing
                        }
                        GlassCircle(Icons.Rounded.SkipNext, 48.dp) {}
                        GlassCircle(Icons.Rounded.Shuffle, 48.dp) {}
                        GlassCircle(
                            if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            48.dp,
                            tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        ) { liked = !liked }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            Modifier
                                .height(52.dp)
                                .glass(CircleShape)
                                .clip(CircleShape)
                                .padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            tabs.forEachIndexed { i, icon ->
                                val selected = i == tab
                                Box(
                                    Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .then(
                                            if (selected) Modifier.background(Color.White.copy(alpha = 0.26f)) else Modifier,
                                        )
                                        .clickable { tab = i },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        icon,
                                        null,
                                        Modifier.size(22.dp),
                                        tint = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        GlassCircle(Icons.Rounded.Add, 48.dp) {}
                        GlassCircle(Icons.Rounded.Settings, 48.dp) {}
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AppSwitch(enabled, { enabled = it })
                        LiquidSlider(
                            value = level,
                            onValueChange = { level = it },
                            valueRange = 0f..1f,
                            modifier = Modifier.weight(1f),
                        )
                        GlassCircle(Icons.Rounded.MoreVert, 48.dp) {}
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassCircle(
    icon: ImageVector,
    size: Dp,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    Box(
        Modifier
            .size(size)
            .glass(CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * 0.46f), tint = tint)
    }
}

/** A mid-bright wash with dots, stripes, rings and soft blobs: detail for the glass to bend. */
@Composable
private fun DemoBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            Brush.linearGradient(
                listOf(Color(0xFF6F8F8A), Color(0xFFC0A878), Color(0xFF8C7A9E)),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )
        // A dot grid, so the frost has fine detail to soften.
        val gap = 20.dp.toPx()
        var y = gap / 2f
        while (y < size.height) {
            var x = gap / 2f
            while (x < size.width) {
                drawCircle(Color.White.copy(alpha = 0.16f), 1.4.dp.toPx(), Offset(x, y))
                x += gap
            }
            y += gap
        }
        // Wide diagonal stripes, so the lens bend reads along the rim.
        val band = 34.dp.toPx()
        var start = -size.height
        while (start < size.width) {
            drawLine(
                Color.White.copy(alpha = 0.07f),
                Offset(start, 0f),
                Offset(start + size.height, size.height),
                strokeWidth = 14.dp.toPx(),
            )
            start += band
        }
        // Rings and soft blobs, so the blur has edges and colour fields to move.
        val ring = size.minDimension * 0.36f
        drawCircle(Color.White.copy(alpha = 0.18f), ring, Offset(size.width * 0.84f, size.height * 0.18f), style = Stroke(2.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.12f), ring * 1.4f, Offset(size.width * 0.84f, size.height * 0.18f), style = Stroke(2.dp.toPx()))
        drawCircle(Color(0xFF3E4A52).copy(alpha = 0.28f), size.minDimension * 0.30f, Offset(size.width * 0.12f, size.height * 0.85f))
        drawCircle(Color(0xFF6B5B4A).copy(alpha = 0.22f), size.minDimension * 0.22f, Offset(size.width * 0.55f, size.height * 0.10f))
    }
}

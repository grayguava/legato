package com.grayguava.legato.ui.settings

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.settings.GlassTuning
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
 * the fringe it throws. The sample at the top is real glass over a busy wash,
 * so every change shows before it reaches the rest of the app.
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
                .height(232.dp),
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
 * Five pieces of glass over a busy wash: a play pill, two round buttons, a
 * player card and a segmented control. The stripes, rings and wordmark behind
 * make blur, bend and fringe readable at a glance.
 */
@Composable
private fun GlassDemo(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.clip(shape)) {
        GlassBackground(
            background = {
                DemoBackdrop()
                Text(
                    "Legato",
                    color = Color.White.copy(alpha = 0.94f),
                    fontSize = 38.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 18.dp, top = 14.dp),
                )
            },
        ) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.Bottom,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .glass(CircleShape)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.PlayArrow, null, tint = MaterialTheme.colorScheme.onSurface)
                            Spacer(Modifier.width(6.dp))
                            Text("Play", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    GlassIconButton(Icons.Filled.Shuffle, "Shuffle")
                    GlassIconButton(Icons.Filled.FavoriteBorder, "Like")
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .glass(RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1D3557), Color(0xFFE63946)),
                                ),
                            ),
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Tum Hi Ho",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "Arijit Singh",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        "3:42",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier
                        .height(36.dp)
                        .glass(CircleShape)
                        .clip(CircleShape)
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .height(30.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.24f))
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Home", style = MaterialTheme.typography.labelLarge)
                    }
                    Box(Modifier.height(30.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "Library",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Box(
        Modifier
            .size(48.dp)
            .glass(CircleShape)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = MaterialTheme.colorScheme.onSurface)
    }
}

/** A bright wash with stripes, rings and dots: detail for the glass to bend. */
@Composable
private fun DemoBackdrop() {
    Canvas(Modifier.fillMaxSize()) {
        drawRect(
            Brush.linearGradient(
                listOf(Color(0xFFE75A7C), Color(0xFFF2C14E), Color(0xFF4C86A8)),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )
        // Diagonal stripes, so the lens bend reads along the rim.
        val step = 26.dp.toPx()
        var x = -size.height
        while (x < size.width) {
            drawLine(
                Color.White.copy(alpha = 0.10f),
                Offset(x, 0f),
                Offset(x + size.height, size.height),
                strokeWidth = 10.dp.toPx(),
            )
            x += step
        }
        // Rings and dots, so the blur has shapes with edges to soften.
        val ring = size.minDimension * 0.34f
        drawCircle(Color.White.copy(alpha = 0.20f), ring, Offset(size.width * 0.82f, size.height * 0.24f), style = Stroke(2.dp.toPx()))
        drawCircle(Color.White.copy(alpha = 0.14f), ring * 1.35f, Offset(size.width * 0.82f, size.height * 0.24f), style = Stroke(2.dp.toPx()))
        drawCircle(Color(0xFF14213D).copy(alpha = 0.30f), ring * 0.72f, Offset(size.width * 0.16f, size.height * 0.78f))
        drawCircle(Color.White.copy(alpha = 0.35f), 5.dp.toPx(), Offset(size.width * 0.62f, size.height * 0.18f))
        drawCircle(Color.White.copy(alpha = 0.25f), 3.dp.toPx(), Offset(size.width * 0.72f, size.height * 0.34f))
        drawCircle(Color.White.copy(alpha = 0.25f), 4.dp.toPx(), Offset(size.width * 0.30f, size.height * 0.46f))
    }
}

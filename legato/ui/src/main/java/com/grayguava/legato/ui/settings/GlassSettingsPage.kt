package com.grayguava.legato.ui.settings

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
 * the fringe it throws. The sample at the top is real glass over a bright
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
                .height(176.dp),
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
                summary = "Colour lift; ${"%.2f".format(tune.vibrancy)}× richer, 1 leaves it alone",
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
                summary = "How hard the rim pulls; ${"%.1f".format(tune.refraction)}× the lens depth",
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
        Spacer(Modifier.height(24.dp))
    }
}

/** A glass pill and a round button over a bright wash, so the material shows itself. */
@Composable
private fun GlassDemo(modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier.clip(shape)) {
        GlassBackground(
            background = {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFE75A7C), Color(0xFFF2C14E), Color(0xFF4C86A8)),
                            ),
                        ),
                ) {
                    // Hard-edged shapes near the rim make the bend and the fringe readable.
                    Box(
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 28.dp, top = 30.dp)
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.5f)),
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 40.dp, bottom = 22.dp)
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.28f)),
                    )
                    Text(
                        "Legato",
                        color = Color.White.copy(alpha = 0.92f),
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
            },
        ) {
            Row(
                Modifier.fillMaxSize().padding(horizontal = 22.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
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
                Box(
                    Modifier
                        .size(52.dp)
                        .glass(CircleShape)
                        .clip(CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Shuffle, null, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

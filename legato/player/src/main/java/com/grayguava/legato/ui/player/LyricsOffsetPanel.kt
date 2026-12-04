package com.grayguava.legato.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.components.MenuSeparatorLine

/**
 * Shifts this song's lyrics earlier or later when they run out of step with
 * the audio, as a page of the player's menu. Kept per song. Starts from
 * [autoMs], the shift found by comparing lyrics sources, until one is set
 * here; Reset goes back to it.
 */
@Composable
public fun LyricsOffsetPanel(videoId: String, autoMs: Long, onBack: () -> Unit) {
    val lyrics by AppSettings.lyrics.collectAsState()
    val manual = lyrics.offsets[videoId]
    val ms = manual ?: autoMs
    // A chosen 0 is kept when there's an automatic shift it overrides.
    fun set(v: Long) = AppSettings.setLyricsOffset(videoId, v.coerceIn(-10_000, 10_000), keepZero = autoMs != 0L)

    MenuPageHeader("Lyrics offset", onBack)

    Column(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            when {
                ms == 0L -> "In step"
                ms > 0 -> "%.1f s earlier".format(ms / 1000f)
                else -> "%.1f s later".format(-ms / 1000f)
            },
            color = PanelInk, fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 2.dp),
        )
        if (manual == null && autoMs != 0L) {
            Text(
                "Set to match the other lyrics sources",
                color = PanelSecondary, fontSize = 12.sp,
                modifier = Modifier.padding(top = 3.dp),
            )
        }
        Text(
            "Earlier if the words come after the singing, later if they come before.",
            color = PanelSecondary, fontSize = 13.sp, lineHeight = 17.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 12.dp),
        )
        // A 2x2 grid: one slab, split by hairlines, the earlier shifts above the later ones.
        val steps = listOf(
            listOf(-500L to "−0.5", -100L to "−0.1"),
            listOf(100L to "+0.1", 500L to "+0.5"),
        )
        val grid = RoundedCornerShape(12.dp)
        Column(
            Modifier.fillMaxWidth().clip(grid)
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.08f), grid),
        ) {
            steps.forEachIndexed { r, row ->
                if (r > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.10f)))
                Row(Modifier.fillMaxWidth().height(44.dp)) {
                    row.forEachIndexed { c, (step, label) ->
                        if (c > 0) Box(Modifier.width(1.dp).fillMaxHeight().background(Color.White.copy(alpha = 0.10f)))
                        val interaction = remember { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        Box(
                            Modifier.weight(1f).fillMaxHeight()
                                .background(if (pressed) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                                .clickable(interactionSource = interaction, indication = null, role = Role.Button) { set(ms + step) },
                            contentAlignment = Alignment.Center,
                        ) { Text(label, color = PanelInk, fontSize = 15.sp) }
                    }
                }
            }
        }
        if (manual != null) {
            MenuSeparatorLine()
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { AppSettings.setLyricsOffset(videoId, 0) }
                    .heightIn(min = 44.dp)
                    .padding(start = 12.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { Text("Reset to automatic", color = PanelInk, fontSize = 17.sp) }
        }
    }
}

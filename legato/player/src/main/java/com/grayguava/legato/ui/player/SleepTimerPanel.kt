package com.grayguava.legato.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.legato.audio.playback.SleepTimer
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.components.AppSwitch
import com.grayguava.legato.ui.components.FocusRing
import com.grayguava.legato.ui.components.MenuSeparatorLine
import com.grayguava.legato.ui.icons.SfIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val MINUTES = listOf(15, 30, 45, 60, 90)
private val PanelInk = Color.White.copy(alpha = 0.92f)
private val PanelSecondary = Color.White.copy(alpha = 0.60f)

/**
 * The sleep timer as a page of the player's menu: while a timer runs, a ring
 * counts it down with buttons to add time or turn it off; below, rows for how
 * long to play on, or until the song ends. Picking one lights its row and the
 * panel closes a moment later.
 */
@Composable
public fun SleepTimerPanel(onBack: () -> Unit, onPicked: () -> Unit) {
    val state by SleepTimer.state.collectAsState()
    val ui by AppSettings.ui.collectAsState()
    val still = ui.reduceAnimation
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<Any?>(null) }
    fun pick(key: Any, start: () -> Unit) {
        if (picked != null) return
        picked = key
        start()
        scope.launch {
            if (!still) delay(380)
            onPicked()
        }
    }

    // The back button, in the same round tile the menu puts Share in.
    Row(
        Modifier.fillMaxWidth().height(60.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val backInteraction = remember { MutableInteractionSource() }
        val backPressed by backInteraction.collectIsPressedAsState()
        Box(
            Modifier.size(36.dp).clip(CircleShape)
                .background(if (backPressed) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                .clickable(interactionSource = backInteraction, indication = null, role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Icon(SfIcons.Back, "Back", tint = PanelInk, modifier = Modifier.size(26.dp)) }
    }
    Text(
        "Sleep timer",
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        color = PanelInk, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )

    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        AnimatedVisibility(
            visible = state != SleepTimer.State.Off,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Running(state, still, onAdd = { SleepTimer.addMinutes(5) }, onOff = { SleepTimer.cancel() })
        }

        val playback by AppSettings.playback.collectAsState()
        Row(
            Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(10.dp)).clickable {
                AppSettings.updatePlayback { it.copy(sleepWindDown = !it.sleepWindDown) }
            }.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Wind down", color = PanelInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "The music fades away over the last few minutes and the player dims",
                    color = PanelSecondary, fontSize = 12.sp, lineHeight = 15.sp,
                )
            }
            Spacer(Modifier.width(8.dp))
            AppSwitch(playback.sleepWindDown, { v -> AppSettings.updatePlayback { it.copy(sleepWindDown = v) } })
        }

        ChoiceRow("5 minutes", lit = picked == 5) { pick(5) { SleepTimer.startMinutes(5) } }
        ChoiceRow("15 minutes", lit = picked == 15) { pick(15) { SleepTimer.startMinutes(15) } }
        ChoiceRow("30 minutes", lit = picked == 30) { pick(30) { SleepTimer.startMinutes(30) } }
        ChoiceRow("45 minutes", lit = picked == 45) { pick(45) { SleepTimer.startMinutes(45) } }
        ChoiceRow("60 minutes", lit = picked == 60) { pick(60) { SleepTimer.startMinutes(60) } }
        MenuSeparatorLine()
        ChoiceRow("End of song", lit = picked === EndOfSong) { pick(EndOfSong) { SleepTimer.endOfTrack() } }
    }
}

private object EndOfSong

/** The running timer: a ring that empties as time runs out, the time left, and controls. */
@Composable
private fun Running(state: SleepTimer.State, still: Boolean, onAdd: () -> Unit, onOff: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state) {
        while (state is SleepTimer.State.At) {
            now = System.currentTimeMillis()
            delay(250)
        }
    }
    val at = state as? SleepTimer.State.At
    val target = at?.let { ((it.endsAtMs - now).toFloat() / (it.endsAtMs - it.startedAtMs).coerceAtLeast(1)).coerceIn(0f, 1f) } ?: 1f
    val fraction by animateFloatAsState(target, if (still) snap() else spring(stiffness = 120f), label = "left")
    val scheme = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp).clip(RoundedCornerShape(24.dp))
            .background(scheme.primary.copy(alpha = 0.14f))
            .border(1.dp, scheme.primary.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
            val track = scheme.onSurface.copy(alpha = 0.1f)
            val ink = scheme.primary
            Canvas(Modifier.size(72.dp)) {
                val w = 6.dp.toPx()
                val box = Size(size.width - w, size.height - w)
                val tl = Offset(w / 2, w / 2)
                drawArc(track, 0f, 360f, false, tl, box, style = Stroke(w))
                drawArc(ink, -90f, 360f * fraction, false, tl, box, style = Stroke(w, cap = StrokeCap.Round))
            }
            if (at != null) {
                val left = ((at.endsAtMs - now) / 1000).coerceAtLeast(0)
                Text(
                    if (left >= 3600) "%d:%02d".format(left / 3600, left / 60 % 60) else "%d:%02d".format(left / 60, left % 60),
                    color = PanelInk,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Icon(SfIcons.MusicNote, null, Modifier.size(26.dp), tint = ink)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                if (at != null) "Stops when the ring runs out" else "Stops when this song ends",
                style = MaterialTheme.typography.bodyMedium,
                color = PanelSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (at != null) PanelButton("+5 min", onClick = onAdd, modifier = Modifier.weight(1f))
                PanelButton("Turn off", onClick = onOff, modifier = Modifier.weight(1f), danger = true)
            }
        }
    }
}

/** A small capsule action inside the panel, in the menu's own white-on-charcoal inks. */
@Composable
private fun PanelButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    val ink = if (danger) scheme.error else PanelInk
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        modifier
            .height(34.dp)
            .clip(CircleShape)
            .background(if (danger) scheme.error.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.12f))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(text, color = ink, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1) }
}

/** One duration as a menu row: the label, and a tick once it is the one picked. */
@Composable
private fun ChoiceRow(label: String, lit: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val glow by animateFloatAsState(if (lit) 1f else 0f, spring(stiffness = 500f), label = "lit")
    val shape = RoundedCornerShape(14.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Color.White.copy(alpha = if (pressed) 0.10f else 0f))
            .background(scheme.primary.copy(alpha = 0.18f * glow))
            .clickable(interactionSource = interaction, indication = FocusRing(shape), role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(start = 12.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = PanelInk, fontSize = 17.sp, modifier = Modifier.weight(1f))
        if (lit) Icon(SfIcons.Check, null, tint = PanelInk, modifier = Modifier.size(18.dp))
    }
}

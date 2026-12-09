package com.grayguava.legato.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.grayguava.legato.ui.icons.SfIcons

internal val PanelInk = Color.White.copy(alpha = 0.92f)
internal val PanelSecondary = Color.White.copy(alpha = 0.60f)

/** A page's head: the round back tile the menu puts Share in, then its title. */
@Composable
internal fun MenuPageHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(60.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        Box(
            Modifier.size(36.dp).clip(CircleShape)
                .background(if (pressed) Color.White.copy(alpha = 0.10f) else Color.Transparent)
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) { Icon(SfIcons.ChevronLeft, "Back", tint = PanelInk, modifier = Modifier.size(26.dp)) }
    }
    Text(
        title,
        Modifier.fillMaxWidth().padding(bottom = 10.dp),
        color = PanelInk, fontSize = 17.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
    )
}

/** A small capsule action inside a page, in the menu's own white-on-charcoal inks. */
@Composable
internal fun PanelButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, danger: Boolean = false) {
    val scheme = androidx.compose.material3.MaterialTheme.colorScheme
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

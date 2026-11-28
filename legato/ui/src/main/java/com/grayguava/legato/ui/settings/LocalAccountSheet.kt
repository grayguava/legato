package com.grayguava.legato.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.grayguava.legato.library.account.AccountStore
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.components.FloatingCard
import com.grayguava.legato.ui.components.RowDivider
import com.grayguava.legato.ui.components.SettingRow
import com.grayguava.legato.ui.icons.SfIcons

/**
 * Edits the local "Your Legato account": a name and a photo with no session
 * behind them. Changes land as they are made, so closing the sheet keeps them.
 */
@Composable
internal fun LocalAccountSheet(onDismiss: () -> Unit, onPickPhoto: () -> Unit) {
    val local by AccountStore.local.collectAsState()
    val google by AccountStore.account.collectAsState()
    var name by remember { mutableStateOf(local?.name.orEmpty()) }
    val photo = local?.photo ?: google?.thumbnailUrl
    FloatingCard(onDismiss = onDismiss, title = "Your Legato account", contentPadding = PaddingValues(0.dp)) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Artwork(photo, Modifier.size(84.dp), CircleShape, placeholder = SfIcons.Person)
            OutlinedTextField(
                value = name,
                onValueChange = { typed ->
                    name = typed
                    AccountStore.updateLocal { it.copy(name = typed) }
                },
                singleLine = true,
                placeholder = { Text("Name") },
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
            )
            Text(
                "Shown on the home screen and the account button. Signing in is not needed.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        SettingRow(
            "Choose photo",
            summary = "An image from this phone",
            icon = SfIcons.Account,
            onClick = onPickPhoto,
        )
        if (local?.photo != null) {
            RowDivider()
            SettingRow("Remove photo", icon = SfIcons.Trash, onClick = { AccountStore.clearLocalPhoto() })
        }
        if (local != null) {
            RowDivider()
            SettingRow(
                "Clear your Legato account",
                summary = "Your Google accounts stay signed in",
                icon = SfIcons.Trash,
                titleColor = MaterialTheme.colorScheme.error,
                onClick = {
                    AccountStore.clearLocal()
                    onDismiss()
                },
            )
        }
    }
}

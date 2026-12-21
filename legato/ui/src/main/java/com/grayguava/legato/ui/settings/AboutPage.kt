package com.grayguava.legato.ui.settings

import android.content.Intent
import android.text.format.Formatter
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.grayguava.legato.library.LogExport
import com.grayguava.legato.ui.BuildConfig
import com.grayguava.legato.ui.components.FloatingDialog
import com.grayguava.legato.ui.components.GroupCard
import com.grayguava.legato.ui.components.NavRow
import com.grayguava.legato.ui.components.PillSegmented
import com.grayguava.legato.ui.components.RowDivider
import com.grayguava.legato.ui.components.SheetButton
import com.grayguava.legato.ui.components.Support
import com.grayguava.legato.ui.icons.SfIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The app's own page: the repository, its version and the log to send with a report. */
@Composable
internal fun AboutPage(onOpenUpdates: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var diagnostics by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(16.dp))
        GroupCard {
            NavRow(
                "Star on GitHub",
                {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Support.REPO.toUri())) }
                },
                summary = "Helps other people find Legato",
                icon = GitHubMark,
            )
            RowDivider()
            NavRow(
                "Join Discord",
                {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, "https://discord.gg/eKAw6XxUM5".toUri())) }
                },
                summary = "Community chat and support",
                icon = DiscordMark,
            )
            RowDivider()
            NavRow(
                "Updates",
                onOpenUpdates,
                summary = "Check for a newer release and install it",
                icon = SfIcons.Phone,
                value = BuildConfig.VERSION_NAME,
            )
            RowDivider()
            NavRow(
                "App diagnostics",
                { diagnostics = true },
                summary = "Export or clear this app's log",
                icon = SfIcons.Bug,
            )
        }
        Spacer(Modifier.height(24.dp))
    }

    if (diagnostics) {
        // The export runs on this page's scope, not the dialog's: dismissing
        // the dialog would cancel the dialog scope before the log is read.
        DiagnosticsDialog(
            onDismiss = { diagnostics = false },
            onExport = { hours ->
                scope.launch {
                    val log = LogExport.recent(hours)
                    val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Legato ${BuildConfig.VERSION_NAME} log")
                        .putExtra(Intent.EXTRA_TEXT, log)
                    context.startActivity(Intent.createChooser(send, "Share log"))
                }
            },
        )
    }
}

private enum class DiagTab(val label: String) {
    Export("Export"),
    Manage("Manage"),
}

/**
 * Export or clear the app's log, in a popup like the playlist privacy one:
 * a segmented switch up top. Export picks how far back the log goes
 * (1/3/6/12 hours) and shares it; Manage only measures and clears.
 */
@Composable
private fun DiagnosticsDialog(onDismiss: () -> Unit, onExport: (Int) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by remember { mutableStateOf(DiagTab.Export) }
    var hours by remember { mutableStateOf(1) }
    var logBytes by remember { mutableLongStateOf(-1L) }
    LaunchedEffect(tab) {
        if (tab == DiagTab.Manage) {
            logBytes = withContext(Dispatchers.IO) { LogExport.logSizeBytes() }
        }
    }
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("App diagnostics") },
        text = {
            Column {
                PillSegmented(DiagTab.entries, tab, { it.label }, { tab = it })
                when (tab) {
                    DiagTab.Export -> {
                        PillSegmented(listOf(1, 3, 6, 12), hours, { "$it h" }, { hours = it }, Modifier.padding(top = 12.dp))
                        Text(
                            if (hours == 1) "Log lines from the last hour." else "Log lines from the last $hours hours.",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        )
                    }
                    DiagTab.Manage -> {
                        Text(
                            if (logBytes < 0) "Measuring log size…" else "Log data on this phone: ${Formatter.formatShortFileSize(context, logBytes)}",
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .height(44.dp)
                                .clip(CircleShape)
                                .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                .clickable(enabled = logBytes > 0) {
                                    scope.launch(Dispatchers.IO) { LogExport.clearLogs() }
                                    logBytes = 0
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "Clear log",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.error.copy(alpha = if (logBytes > 0) 1f else 0.35f),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            when (tab) {
                DiagTab.Export -> SheetButton(
                    "Export",
                    onClick = {
                        onExport(hours)
                        onDismiss()
                    },
                )
                DiagTab.Manage -> SheetButton("Done", onClick = onDismiss)
            }
        },
        dismissButton = if (tab == DiagTab.Export) {
            { SheetButton("Cancel", onClick = onDismiss, closes = true) }
        } else null,
    )
}

/** The Discord mark, drawn from its own 24 dp path. */
private val DiscordMark: ImageVector by lazy {
    ImageVector.Builder(
        name = "Discord",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(
            "M20.317 4.37a19.791 19.791 0 0 0-4.885-1.515a.074.074 0 0 0-.079.037c-.21.375-.444.864-.608 1.25a18.27 18.27 0 0 0-5.487 0a12.64 12.64 0 0 0-.617-1.25a.077.077 0 0 0-.079-.037A19.736 19.736 0 0 0 3.677 4.37a.07.07 0 0 0-.032.027C.533 9.046-.32 13.58.099 18.057a.082.082 0 0 0 .031.057a19.9 19.9 0 0 0 5.993 3.03a.078.078 0 0 0 .084-.028a14.09 14.09 0 0 0 1.226-1.994a.076.076 0 0 0-.041-.106a13.107 13.107 0 0 1-1.872-.892a.077.077 0 0 1-.008-.128c.126-.094.252-.192.372-.291a.074.074 0 0 1 .077-.01c3.928 1.793 8.18 1.793 12.062 0a.074.074 0 0 1 .078.01c.12.098.246.198.373.292a.077.077 0 0 1-.006.127a12.3 12.3 0 0 1-1.873.892a.077.077 0 0 0-.041.107c.36.698.772 1.362 1.225 1.993a.076.076 0 0 0 .084.028a19.84 19.84 0 0 0 6.002-3.03a.077.077 0 0 0 .032-.054c.5-5.177-.838-9.674-3.549-13.66a.061.061 0 0 0-.031-.03M8.02 15.33c-1.182 0-2.157-1.085-2.157-2.419c0-1.333.955-2.418 2.157-2.418c1.21 0 2.176 1.096 2.157 2.418c0 1.334-.956 2.419-2.157 2.419m7.974 0c-1.182 0-2.157-1.085-2.157-2.419c0-1.333.955-2.418 2.157-2.418c1.21 0 2.176 1.096 2.157 2.418c0 1.334-.947 2.419-2.157 2.419Z",
        ).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()
}

/** The GitHub mark, drawn from its own 24 dp path. */
private val GitHubMark: ImageVector by lazy {
    ImageVector.Builder(
        name = "GitHub",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = PathParser().parsePathString(
            "M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 " +
                "0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 " +
                "3.633 17.7c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 " +
                "1.835 2.809 1.305 3.495.998.108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 " +
                "0-1.31.465-2.38 1.235-3.22-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 " +
                "1.98-.399 3-.405 1.02.006 2.04.138 3 .405 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 " +
                "2.873.12 3.176.765.84 1.23 1.91 1.23 3.22 0 4.61-2.805 5.625-5.475 5.92.42.36.81 " +
                "1.096.81 2.22 0 1.606-.015 2.896-.015 3.286 0 .315.21.69.825.57C20.565 22.092 24 " +
                "17.592 24 12.297c0-6.627-5.373-12-12-12",
        ).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()
}

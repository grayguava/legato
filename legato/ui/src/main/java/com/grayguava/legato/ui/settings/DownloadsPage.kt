package com.grayguava.legato.ui.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.download.DownloadState
import com.grayguava.legato.download.Downloads
import com.grayguava.legato.ui.components.GroupCard
import com.grayguava.legato.ui.components.RowDivider
import com.grayguava.legato.ui.components.SettingRow
import com.grayguava.legato.ui.icons.SfIcons
import kotlin.math.roundToInt

/**
 * The songs kept on this phone: what state each download is in, and a way to
 * take one back off the device. A failed row retries on tap.
 */
@Composable
internal fun DownloadsPage() {
    val context = LocalContext.current
    val entries by Downloads.entries.collectAsState()
    val list = entries.values.sortedBy { it.title.lowercase() }

    Column(Modifier.fillMaxWidth()) {
        Text(
            "Songs kept on this phone play with no connection. A download uses the quality set for the network it was started on, under Audio quality.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
        )
        if (list.isEmpty()) {
            Text(
                "Nothing downloaded yet. Download a song from its menu.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        } else {
            GroupCard {
                list.forEachIndexed { i, entry ->
                    if (i > 0) RowDivider()
                    val summary = when (entry.state) {
                        DownloadState.DONE -> "${entry.artist} · ${Formatter.formatShortFileSize(context, entry.bytes)}"
                        DownloadState.QUEUED -> "${entry.artist} · Waiting"
                        DownloadState.DOWNLOADING -> "${entry.artist} · Downloading ${(entry.progress * 100).roundToInt()}%"
                        DownloadState.FAILED -> "${entry.artist} · ${entry.error ?: "Download failed"}"
                    }
                    SettingRow(
                        entry.title,
                        summary = summary,
                        icon = SfIcons.Download,
                        below = if (entry.state == DownloadState.DOWNLOADING) {
                            {
                                LinearProgressIndicator(
                                    progress = { entry.progress },
                                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                                )
                            }
                        } else if (entry.state == DownloadState.QUEUED) {
                            {
                                LinearProgressIndicator(
                                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(CircleShape),
                                )
                            }
                        } else {
                            null
                        },
                        onClick = if (entry.state == DownloadState.FAILED) {
                            { Downloads.enqueue(context, Song(entry.videoId, entry.title, entry.artist, null)) }
                        } else {
                            null
                        },
                        trailing = {
                            IconButton(onClick = { Downloads.remove(context, entry.videoId) }) {
                                Icon(SfIcons.Trash, "Remove download")
                            }
                        },
                    )
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

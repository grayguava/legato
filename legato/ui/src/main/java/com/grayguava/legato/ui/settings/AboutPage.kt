package com.grayguava.legato.ui.settings

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.grayguava.legato.library.LogExport
import com.grayguava.legato.ui.BuildConfig
import com.grayguava.legato.ui.components.GroupCard
import com.grayguava.legato.ui.components.NavRow
import com.grayguava.legato.ui.components.RowDivider
import com.grayguava.legato.ui.components.Support
import com.grayguava.legato.ui.components.glass
import com.grayguava.legato.ui.icons.SfIcons
import kotlinx.coroutines.launch

/** The app's own page: the repository, its version and the log to send with a report. */
@Composable
internal fun AboutPage(onOpenUpdates: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 26.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(GitHubMark, "GitHub", Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.width(20.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Star on GitHub",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "A star helps other people find Legato",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier
                        .align(Alignment.End)
                        .height(40.dp)
                        .glass(CircleShape)
                        .clip(CircleShape)
                        .clickable {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Support.REPO.toUri())) }
                        }
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(SfIcons.Star, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Star", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
        GroupCard {
            NavRow(
                "Updates",
                onOpenUpdates,
                summary = "Check for a newer release and install it",
                icon = SfIcons.Phone,
                value = BuildConfig.VERSION_NAME,
            )
            RowDivider()
            NavRow(
                "Export diagnostics",
                {
                    scope.launch {
                        val log = LogExport.recent()
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, "Legato ${BuildConfig.VERSION_NAME} log")
                            .putExtra(Intent.EXTRA_TEXT, log)
                        context.startActivity(Intent.createChooser(send, "Share log"))
                    }
                },
                summary = "Share this app's recent log for troubleshooting",
                icon = SfIcons.Bug,
            )
        }
        Spacer(Modifier.height(24.dp))
    }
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

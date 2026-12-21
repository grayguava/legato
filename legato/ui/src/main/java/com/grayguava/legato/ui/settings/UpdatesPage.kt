package com.grayguava.legato.ui.settings

import android.os.Build
import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.BuildConfig
import com.grayguava.legato.ui.components.GroupCard
import com.grayguava.legato.ui.components.GroupLabel
import com.grayguava.legato.ui.components.NavRow
import com.grayguava.legato.ui.components.RowDivider
import com.grayguava.legato.ui.components.SettingRow
import com.grayguava.legato.ui.components.ToggleRow
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.legato.ui.update.ApkCache
import com.grayguava.legato.ui.update.UpdateError
import com.grayguava.legato.ui.update.UpdatePhase
import com.grayguava.legato.ui.update.UpdateStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The app's own page: what version this is, whether a newer one is out, and
 * the apk the update check keeps. Nothing here runs on its own except the
 * startup look the switch turns on.
 */
@Composable
internal fun UpdatesPage() {
    val phase by UpdateStore.phase.collectAsState()
    val settings by AppSettings.updates.collectAsState()
    val context = LocalContext.current
    var cacheBytes by remember { mutableLongStateOf(0L) }
    LaunchedEffect(phase) {
        cacheBytes = withContext(Dispatchers.IO) { ApkCache.usedBytes(context) }
    }
    val size = { bytes: Long -> Formatter.formatShortFileSize(context, bytes) }

    // The build's facts as one table: no icons, so every name starts at the card's
    // left edge and every answer lines up on the right.
    GroupCard(Modifier.padding(top = 24.dp)) {
        InfoRow(
            "App version",
            BuildConfig.VERSION_NAME,
            summary = lastLook(settings.lastCheckedAt),
        )
        RowDivider(start = 20.dp)
        InfoRow("Android version", androidVersion())
        RowDivider(start = 20.dp)
        InfoRow("API level", Build.VERSION.SDK_INT.toString())
        RowDivider(start = 20.dp)
        InfoRow("CPU architecture", Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown")
    }

    GroupLabel("Update")
    GroupCard {
        when (val current = phase) {
            is UpdatePhase.Checking -> SettingRow(
                "Checking for updates",
                summary = "Asking GitHub which release is newest",
                icon = SfIcons.Restart,
                enabled = false,
            )
            is UpdatePhase.Available -> {
                NavRow(
                    "Download v${current.release.version}",
                    { UpdateStore.download() },
                    summary = "${size(current.apk.bytes)} - you choose when to install it",
                    icon = SfIcons.Download,
                )
                RowDivider()
                NavRow(
                    "Get the apk directly",
                    {
                        runCatching {
                            context.startActivity(
                                android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(current.apk.url),
                                ),
                            )
                        }
                    },
                    summary = "Opens the file in your browser, bypassing Legato's installer",
                    icon = SfIcons.Download,
                )
            }
            is UpdatePhase.Downloading -> SettingRow(
                "Downloading ${current.release.version}",
                summary = "${size(current.done)} of ${size(current.total)}",
                icon = SfIcons.Download,
                enabled = false,
                trailing = {
                    Text(
                        "${percent(current.done, current.total)}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                below = {
                    LinearProgressIndicator(
                        progress = { (current.done.toFloat() / current.total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp, end = 20.dp),
                    )
                },
            )
            is UpdatePhase.Ready -> NavRow(
                "Install ${current.release.version}",
                { UpdateStore.install(context) },
                summary = "Android asks before it replaces the app",
                icon = SfIcons.Install,
            )
            is UpdatePhase.Failed -> {
                NavRow(
                    "Try again",
                    {
                        if (current.release != null) UpdateStore.download() else UpdateStore.check(quiet = false)
                    },
                    summary = listOfNotNull(current.reason.message(), current.detail).joinToString("\n"),
                    icon = SfIcons.Restart,
                    titleColor = MaterialTheme.colorScheme.error,
                )
                if (current.release != null) {
                    RowDivider()
                    NavRow(
                        "Check for updates",
                        { UpdateStore.check(quiet = false) },
                        summary = current.release.version + " is the newest release GitHub has",
                        icon = SfIcons.Info,
                    )
                }
            }
            is UpdatePhase.UpToDate -> NavRow(
                "Check for updates",
                { UpdateStore.check(quiet = false) },
                summary = "You are on the newest release",
                icon = SfIcons.Restart,
            )
            is UpdatePhase.Idle -> NavRow(
                "Check for updates",
                { UpdateStore.check(quiet = false) },
                summary = "Ask GitHub for a newer release",
                icon = SfIcons.Restart,
            )
        }
    }

    GroupLabel("At startup")
    GroupCard {
        ToggleRow(
            "Check for updates on startup",
            settings.checkOnStartup,
            { on ->
                AppSettings.updateUpdates { it.copy(checkOnStartup = on) }
                if (on) UpdateStore.check(quiet = true)
            },
            summary = "Asks GitHub once when the app opens, at most every 15 minutes",
            icon = SfIcons.Restart,
        )
    }

    if (cacheBytes > 0 && phase !is UpdatePhase.Downloading) {
        GroupLabel("Downloads")
        GroupCard {
            ClearDangerRow(
                title = "Clear update cache",
                summary = "Using ${size(cacheBytes)}",
                confirmLabel = "Clear cache",
                whatGoes = "The downloaded update and its release notes go back to free space. Nothing else changes.",
                onClear = {
                    UpdateStore.clearCache(context)
                    cacheBytes = 0L
                },
            )
        }
    }
}

/** One line of a settings table: a name on the left, its value on the right. */
@Composable
internal fun InfoRow(label: String, value: String, summary: String? = null) {
    SettingRow(
        label,
        summary = summary,
        trailing = {
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
    )
}

/** The Android release and the codename it was made under, when there is one. */
private fun androidVersion(): String =
    androidName(Build.VERSION.SDK_INT)?.let { "${Build.VERSION.RELEASE} ($it)" } ?: Build.VERSION.RELEASE

/**
 * The dessert each API level was developed under, from the oldest release the app
 * runs on. Google stopped printing the name on the home screen with Android 10,
 * but every level has one.
 */
private fun androidName(api: Int): String? = when (api) {
    26, 27 -> "Oreo"
    28 -> "Pie"
    29 -> "Quince Tart"
    30 -> "Red Velvet Cake"
    31, 32 -> "Snow Cone"
    33 -> "Tiramisu"
    34 -> "Upside Down Cake"
    35 -> "Vanilla Ice Cream"
    36 -> "Baklava"
    37 -> "Cinnamon Bun"
    else -> null
}

/** How far a download has got, in whole percent. */
private fun percent(done: Long, total: Long): Int =
    if (total <= 0) 0 else ((done * 100) / total).toInt().coerceIn(0, 100)

/** "Last checked 3 minutes ago", or what to do when there hasn't been a look yet. */
private fun lastLook(at: Long): String =
    if (at == 0L) "Not checked yet"
    else "Last checked " + DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)

/** What went wrong, and what the person reading it can do. */
internal fun UpdateError.message(): String = when (this) {
    UpdateError.OFFLINE -> "Couldn't reach GitHub. Check the connection and try again."
    UpdateError.NO_SPACE -> "This phone doesn't have room for the download."
    UpdateError.NO_CHECKSUM -> "The release published no checksum for its apk, so it wasn't kept."
    UpdateError.CHECKSUM_FETCH -> "The release's checksum file couldn't be downloaded. Check the connection and try again."
    UpdateError.CHECKSUM -> "The download didn't match the release's checksum, so it was deleted. Try again."
    UpdateError.DOWNLOAD -> "The transfer stopped partway. Try again."
    UpdateError.WRONG_PACKAGE -> "The release is for the installed Legato, not this build. Install a release build to update it."
    UpdateError.OLD_APK -> "The release's file is not newer than this build. Nothing was changed."
    UpdateError.SIGNATURE -> "This build is signed with a different key than the release. Install it from the release page instead."
    UpdateError.NO_APK -> "The release has no apk for this phone."
    UpdateError.NO_RELEASE -> "No release has been published yet."
    UpdateError.RATE_LIMIT -> "GitHub has answered this network too many times this hour. Try again a little later."
    UpdateError.INSTALL -> "Android didn't install it. Check that installs from this app are allowed and try again."
}

package com.grayguava.legato.ui.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.withContext

/** How handing the apk to the system installer ended. */
public sealed interface InstallOutcome {
    /** The system installed the apk, and the app is about to be replaced by it. */
    public data object Installed : InstallOutcome

    /** The system is showing its own "install this app?" screen. */
    public data object Asked : InstallOutcome

    /** The system would not install it; [reason] is its own message, when it gave one. */
    public data class Refused(val reason: String) : InstallOutcome
}

/** The install's result, for whichever page asked for it. */
public object InstallResults {
    private val _outcomes = MutableSharedFlow<InstallOutcome>(extraBufferCapacity = 4)
    public val outcomes: SharedFlow<InstallOutcome> = _outcomes.asSharedFlow()

    internal fun report(outcome: InstallOutcome) {
        _outcomes.tryEmit(outcome)
    }
}

/** Told by the system how the install ended, then shows the system's own confirmation when it asks for one. */
public class InstallResultReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, Int.MIN_VALUE)) {
            PackageInstaller.STATUS_SUCCESS -> InstallResults.report(InstallOutcome.Installed)
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                // The typed read is API 33+; below it the same extra by its plain name.
                @Suppress("DEPRECATION")
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT) as? Intent
                }
                if (confirm != null) {
                    runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                InstallResults.report(InstallOutcome.Asked)
            }
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()
                InstallResults.report(InstallOutcome.Refused(message.ifBlank { "The install was refused (status $status)." }))
            }
        }
    }
}

/** Handing a downloaded apk to Android's own installer. */
public object ApkInstaller {
    private const val SESSION_FILE = "legato.apk"

    /** May this app ask Android to install a package? */
    public fun canRequest(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Opens the screen where installs from this app are allowed. */
    public fun openPermission(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    /**
     * Copies [apk] into a system install session and commits it. The system
     * holds its own copy from here, so the file in the cache can go whenever.
     *
     * False when the session could not be prepared at all; whether the install
     * itself succeeded arrives through [InstallResults].
     */
    public suspend fun install(context: Context, apk: File): Boolean = withContext(Dispatchers.IO) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        var sessionId = -1
        try {
            sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                val out = session.openWrite(SESSION_FILE, 0, apk.length())
                try {
                    apk.inputStream().use { input -> input.copyTo(out) }
                    session.fsync(out)
                } finally {
                    runCatching { out.close() }
                }
                session.commit(commitSender(context))
            }
            true
        } catch (e: CancellationException) {
            if (sessionId >= 0) runCatching { installer.abandonSession(sessionId) }
            throw e
        } catch (e: Exception) {
            if (sessionId >= 0) runCatching { installer.abandonSession(sessionId) }
            false
        }
    }

    private fun commitSender(context: Context): IntentSender {
        val intent = Intent(context, InstallResultReceiver::class.java)
        // The system fills in the outcome, so the pending intent has to let it.
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        ).intentSender
    }
}

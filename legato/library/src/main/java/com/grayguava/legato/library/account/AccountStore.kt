package com.grayguava.legato.library.account

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import androidx.core.content.edit
import com.grayguava.legato.base.DebugLog as Log
import com.grayguava.legato.source.innertube.Youtube
import com.grayguava.sourcegato.youtube.YoutubeBrowse
import com.grayguava.sourcegato.api.browse.Account
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** One saved account as the switcher shows it. [active] marks the one playing now. */
public data class SavedAccount(val id: String, val name: String, val email: String, val thumbnailUrl: String?, val active: Boolean)

/** The local "Your Legato account": a name and a photo with no session behind them. */
public data class LocalProfile(
    val name: String = "",
    val photo: String? = null,
    /** Show the signed-in Google profile instead, for anyone who wants it back. */
    val useGoogleDetails: Boolean = false,
    /** Keep the photo on the home screen and leave the name off it. */
    val hideName: Boolean = false,
) {
    public val isEmpty: Boolean get() = name.isBlank() && photo == null && !useGoogleDetails && !hideName
}

/**
 * The signed-in YouTube Music sessions: the login cookie for each, and the
 * profile it belongs to. Several can be saved at once and switched between;
 * one is active and signs every request.
 *
 * Cookies are kept in app-private storage and excluded from Android backups
 * (see res/xml/backup_rules.xml), since they are live credentials. [Innertube]
 * signs requests with the active one; no other token is minted.
 */
public object AccountStore {
    private const val TAG = "AccountStore"
    private const val K_LIST = "accounts_v2"
    private const val K_ACTIVE = "active_id"
    // The local profile, separate from every Google session.
    private const val K_LOCAL_NAME = "local_name"
    private const val K_LOCAL_PHOTO = "local_photo"
    private const val K_LOCAL_GOOGLE = "local_google"
    private const val K_LOCAL_HIDE_NAME = "local_hide_name"
    // Legacy single-account keys, migrated into the list on first run.
    private const val K_COOKIE = "cookie"
    private const val K_NAME = "profile_name"
    private const val K_EMAIL = "profile_email"
    private const val K_PHOTO = "profile_photo"
    private var prefs: SharedPreferences? = null
    /** The app's own context, kept for the local photo file; set by [init]. */
    private var appContext: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    @Serializable
    private data class Stored(val id: String, val cookie: String, val name: String = "", val email: String = "", val photo: String? = null)

    private val saved = mutableListOf<Stored>()
    private var activeId: String? = null

    private val _signedIn = MutableStateFlow(false)
    public val signedIn: StateFlow<Boolean> = _signedIn.asStateFlow()

    private val _account = MutableStateFlow<Account?>(null)
    public val account: StateFlow<Account?> = _account.asStateFlow()

    private val _accounts = MutableStateFlow<List<SavedAccount>>(emptyList())
    /** Every saved account, newest sign-in last, with the active one flagged. */
    public val accounts: StateFlow<List<SavedAccount>> = _accounts.asStateFlow()

    private val _local = MutableStateFlow<LocalProfile?>(null)
    /** The local profile, or null while none is set. */
    public val local: StateFlow<LocalProfile?> = _local.asStateFlow()

    /**
     * Who the app says you are: the local profile when one is set, else the
     * active Google profile. A field the local profile leaves empty falls back
     * to the Google one, so setting only a name keeps the Google photo.
     */
    public val display: StateFlow<Account?> =
        combine(_local, _account) { local, google -> identity(local, google) }
            .stateIn(scope, SharingStarted.Eagerly, null)

    public fun init(context: Context) {
        val p = context.getSharedPreferences("account", Context.MODE_PRIVATE)
        prefs = p
        appContext = context.applicationContext
        saved.clear()
        saved.addAll(load(p))
        if (saved.isEmpty()) migrateLegacy(p)
        _local.value = LocalProfile(
            name = p.getString(K_LOCAL_NAME, "").orEmpty(),
            photo = p.getString(K_LOCAL_PHOTO, null),
            useGoogleDetails = p.getBoolean(K_LOCAL_GOOGLE, false),
            hideName = p.getBoolean(K_LOCAL_HIDE_NAME, false),
        ).takeUnless { it.isEmpty }
        activeId = p.getString(K_ACTIVE, null)?.takeIf { id -> saved.any { it.id == id } } ?: saved.firstOrNull()?.id
        applyActive(announce = false)
        publish()
        if (_signedIn.value) refreshProfile()
    }

    private fun load(p: SharedPreferences): List<Stored> =
        p.getString(K_LIST, null)?.let { runCatching { json.decodeFromString<List<Stored>>(it) }.getOrNull() }
            ?.filter { hasSession(it.cookie) }.orEmpty()

    private fun migrateLegacy(p: SharedPreferences) {
        val cookie = p.getString(K_COOKIE, null)?.takeIf { hasSession(it) } ?: return
        saved.add(Stored(UUID.randomUUID().toString(), cookie, p.getString(K_NAME, null).orEmpty(), p.getString(K_EMAIL, null).orEmpty(), p.getString(K_PHOTO, null)))
        p.edit { remove(K_COOKIE); remove(K_NAME); remove(K_EMAIL); remove(K_PHOTO) }
        persist()
    }

    /** A Google cookie only signs requests if it carries one of the SAPISID cookies. */
    public fun hasSession(cookie: String): Boolean =
        cookie.split(';').any { it.trim().substringBefore('=') in SESSION_COOKIES }

    /** The cookies that name the session, so one sign-in can be told from another. */
    public fun sessionKey(cookie: String): String? =
        cookie.split(';').map { it.trim() }
            .filter { it.substringBefore('=') in SESSION_COOKIES }
            .sorted().joinToString(";")
            .ifBlank { null }

    /** Signs in a freshly captured cookie as a new active account. */
    public fun signIn(cookie: String) {
        val id = UUID.randomUUID().toString()
        saved.add(Stored(id, cookie))
        activeId = id
        fresh = false
        Youtube.innertube.cookie = cookie
        // Verdicts and client stand-downs made under another session don't hold now.
        Youtube.resolver.onSessionChanged()
        _signedIn.value = true
        _account.value = null
        persist()
        publish()
        refreshProfile()
    }

    /** Makes a saved account the active one. */
    public fun switchTo(id: String) {
        if (id == activeId || saved.none { it.id == id }) return
        loading?.cancel()
        activeId = id
        fresh = false
        applyActive(announce = true)
        persist()
        publish()
        if (_signedIn.value) refreshProfile()
    }

    /** Signs out the active account; another saved account takes over if there is one. */
    public fun signOut() {
        loading?.cancel()
        fresh = false
        saved.removeAll { it.id == activeId }
        activeId = saved.firstOrNull()?.id
        applyActive(announce = true)
        persist()
        publish()
        if (_signedIn.value) refreshProfile()
    }

    /** Signs out one saved account; the next takes over if it was the active one. */
    public fun signOut(id: String) {
        if (saved.none { it.id == id }) return
        if (id == activeId) {
            signOut()
            return
        }
        saved.removeAll { it.id == id }
        persist()
        publish()
    }

    /** Changes the local profile; an empty one is the same as none. */
    public fun updateLocal(change: (LocalProfile) -> LocalProfile) {
        _local.value = change(_local.value ?: LocalProfile()).takeUnless { it.isEmpty }
        persistLocal()
    }

    /** Forgets the local name and photo; Google sessions are untouched. */
    public fun clearLocal() {
        val photo = _local.value?.photo
        _local.value = null
        persistLocal()
        deletePhoto(photo)
    }

    /**
     * Keeps a copy of a picked image in app storage and shows it as the local
     * photo. A copy, not the picked URI: the grant on that URI can be taken
     * back, and the photo would go blank with it.
     */
    public fun setLocalPhoto(uri: Uri) {
        val context = appContext ?: return
        scope.launch {
            val dir = File(context.filesDir, "profile")
            dir.mkdirs()
            val previous = _local.value?.photo
            var target: File? = null
            try {
                // A new name every time: the image library keys its cache by path.
                val file = File.createTempFile("avatar-", null, dir)
                target = file
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { input.copyTo(it) }
                } ?: error("No stream for $uri")
            } catch (e: Exception) {
                target?.delete()
                Log.w(TAG, "Couldn't keep the picked photo", e)
                return@launch
            }
            val kept = target ?: return@launch
            // The old copy goes before the new one shows, so a watcher never sees a path that is gone.
            deletePhoto(previous)
            _local.value = (_local.value ?: LocalProfile()).copy(photo = kept.absolutePath)
            persistLocal()
        }
    }

    /** Removes the local photo; the Google one shows again when signed in. */
    public fun clearLocalPhoto() {
        val previous = _local.value?.photo ?: return
        _local.value = _local.value?.copy(photo = null)?.takeUnless { it.isEmpty }
        persistLocal()
        deletePhoto(previous)
    }

    /** Deletes a photo this store kept, and nothing outside its own folder. */
    private fun deletePhoto(path: String?) {
        val context = appContext ?: return
        if (path == null) return
        val file = File(path)
        if (file.parentFile == File(context.filesDir, "profile")) file.delete()
    }

    private fun persistLocal() {
        prefs?.edit {
            val l = _local.value
            putString(K_LOCAL_NAME, l?.name.orEmpty())
            if (l?.photo != null) putString(K_LOCAL_PHOTO, l.photo) else remove(K_LOCAL_PHOTO)
            putBoolean(K_LOCAL_GOOGLE, l?.useGoogleDetails == true)
            putBoolean(K_LOCAL_HIDE_NAME, l?.hideName == true)
        }
    }

    /** The local profile where it says something, the Google profile for the rest. */
    private fun identity(local: LocalProfile?, google: Account?): Account? {
        if (local == null) return google
        // The switch is for signed-in people only: with no Google profile it has nothing to show.
        val shown = if (local.useGoogleDetails && google != null) google else {
            val name = local.name.ifBlank { google?.name.orEmpty() }
            val photo = local.photo ?: google?.thumbnailUrl
            // Nothing of its own to show, and nothing hidden either: the Google profile wins.
            if (name.isBlank() && photo == null && !local.hideName) return google
            Account(sourceId = "youtube", name = name, email = google?.email.orEmpty(), thumbnailUrl = photo)
        }
        // A hidden name leaves the photo and the email behind: the header keeps the mark.
        return Account(sourceId = "youtube", name = if (local.hideName) "" else shown.name, email = shown.email, thumbnailUrl = shown.thumbnailUrl)
    }

    /** Points [Innertube] at the active account's cookie and shows its last-known profile. */
    private fun applyActive(announce: Boolean) {
        val a = saved.firstOrNull { it.id == activeId && hasSession(it.cookie) }
        if (a == null) {
            activeId = null
            Youtube.innertube.cookie = null
            if (announce) Youtube.resolver.onSessionChanged()
            _signedIn.value = false
            _account.value = null
            return
        }
        Youtube.innertube.cookie = a.cookie
        if (announce) Youtube.resolver.onSessionChanged()
        _signedIn.value = true
        _account.value = if (a.name.isNotBlank()) Account(sourceId = "youtube", name = a.name, email = a.email, thumbnailUrl = a.photo) else null
    }

    private fun publish() {
        _accounts.value = saved.map { SavedAccount(it.id, it.name, it.email, it.photo, it.id == activeId) }
    }

    private fun persist() {
        prefs?.edit {
            putString(K_LIST, json.encodeToString(saved.toList()))
            if (activeId != null) putString(K_ACTIVE, activeId) else remove(K_ACTIVE)
        }
    }

    private var loading: Job? = null
    /** Whether this run of the app has read the profile from YouTube Music, not only from last time. */
    @Volatile private var fresh = false

    /**
     * Reads the active account's profile, trying again a few times if the
     * network isn't there yet. The process can start in the background (the
     * widget refreshes after an update, say) before the phone lets it go
     * online, and that process then lives on into the next time the app opens.
     */
    public fun refreshProfile() {
        loading?.cancel()
        val target = activeId
        loading = scope.launch {
            for ((attempt, wait) in RETRY_MS.withIndex()) {
                delay(wait)
                val result = runCatching {
                    Youtube.innertube.ensureSessionScope()
                    Youtube.browse.account()
                }
                if (!_signedIn.value || activeId != target) return@launch
                // No profile in the answer is treated like no answer: the one from last time stays.
                val a = result.getOrNull()
                if (a != null) {
                    _account.value = a
                    fresh = true
                    record(target, a)
                    return@launch
                }
                val why = "Couldn't read the account profile (try ${attempt + 1})"
                result.exceptionOrNull()?.let { Log.w(TAG, why, it) } ?: Log.w(TAG, "$why: no profile in the answer")
            }
        }
    }

    /** Stores the loaded profile on its account and drops any duplicate of the same email. */
    private fun record(id: String?, a: Account) {
        var changed = false
        for (i in saved.indices) if (saved[i].id == id) {
            saved[i] = saved[i].copy(name = a.name, email = a.email, photo = a.thumbnailUrl)
            changed = true
        }
        if (a.email.isNotBlank() && saved.removeAll { it.id != id && it.email == a.email }) changed = true
        if (changed) { persist(); publish() }
    }

    /** Called when the app comes to the front: a signed-in session whose profile didn't load this run tries again. */
    public fun ensureProfile() {
        if (_signedIn.value && !fresh && loading?.isActive != true) refreshProfile()
    }

    private val SESSION_COOKIES = setOf("SAPISID", "__Secure-3PAPISID", "__Secure-1PAPISID")

    /** Waits before each try at the profile: now, then after 3 s, 10 s and 30 s. */
    private val RETRY_MS = listOf(0L, 3_000L, 10_000L, 30_000L)
}

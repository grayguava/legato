package com.grayguava.legato.ui.account

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.viewinterop.AndroidView
import com.grayguava.legato.library.account.AccountStore

private const val MUSIC = "https://music.youtube.com"
private const val DESTROY_AFTER_MS = 1_500L
private const val CONTINUE =
    "https%3A%2F%2Fwww.youtube.com%2Fsignin%3Faction_handle_signin%3Dtrue%26next%3Dhttps%253A%252F%252Fmusic.youtube.com%252F"

/**
 * Where the WebView starts. A normal sign-in asks Google for a silent one
 * when a session already exists; adding an account has to go through
 * AddSession, or Google hands back the signed-in one and the page closes.
 */
internal fun signInUrl(addAccount: Boolean): String = if (addAccount) {
    "https://accounts.google.com/AddSession?service=youtube&continue=$CONTINUE"
} else {
    "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube&passive=true&continue=$CONTINUE"
}

/**
 * Google's own sign-in page in a WebView. Once it lands back on YouTube
 * Music with a session cookie, the cookie is handed to [AccountStore] and
 * the screen closes. The password only ever goes to Google's page.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
public fun LoginScreen(addAccount: Boolean = false, onDone: () -> Unit) {
    var loading by remember { mutableStateOf(true) }
    var finished by remember { mutableStateOf(false) }
    // Google sometimes parks the flow on a page of its own (verify it's you, add a number)
    // after the session is already good. A Done button appears once the cookie can sign in,
    // so those pages never trap the screen.
    var ready by remember { mutableStateOf(false) }
    val initialKey = remember {
        runCatching { CookieManager.getInstance().getCookie(MUSIC) }.getOrNull()?.let { AccountStore.sessionKey(it) }
    }
    // Set once the screen has gone: a page that finishes loading after that is ignored.
    val gone = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    // Some devices (most TVs, and phones with Android System WebView turned off or mid-update)
    // can't make a WebView: creating one throws. That's said here instead of closing the app.
    var unavailable by remember { mutableStateOf(false) }
    DisposableEffect(Unit) { onDispose { gone.set(true) } }
    val main = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    // The page is left once, however many ways ask at the same moment (the back key, the
    // back arrow, a sign-in finishing): a second leave popped the page under this one too.
    val left = remember { java.util.concurrent.atomic.AtomicBoolean(false) }
    val leave = { if (!gone.get() && left.compareAndSet(false, true)) onDone() }
    val web = remember { java.util.concurrent.atomic.AtomicReference<WebView?>(null) }

    /** The cookie music would use right now, or null while there isn't a session in it. */
    fun currentSession(): String? =
        runCatching { CookieManager.getInstance().getCookie(MUSIC) }.getOrNull()?.takeIf { AccountStore.hasSession(it) }

    /** Adding must have produced a different session; otherwise the old account would be saved again. */
    fun usable(cookie: String): Boolean = !addAccount || AccountStore.sessionKey(cookie) != initialKey

    fun finish() {
        if (finished) return
        val cookie = currentSession() ?: return
        if (!usable(cookie)) return
        finished = true
        CookieManager.getInstance().flush()
        AccountStore.signIn(cookie)
        // Closed once this callback has returned: leaving from inside it destroyed
        // the WebView while it was still running the callback, and on some WebView
        // versions that crashed the app outright, signed in or not.
        main.post { leave() }
    }

    fun lookForSession() {
        if (gone.get() || finished) return
        val cookie = currentSession() ?: return
        if (usable(cookie)) ready = true
    }
    // Back steps back through Google's pages first, and leaves only from the first one.
    androidx.activity.compose.BackHandler {
        val page = web.get()
        if (page != null && !left.get() && page.canGoBack()) page.goBack() else leave()
    }

    SignInPage(
        service = "YouTube Music",
        title = if (addAccount) "Add account" else "Sign in",
        gives = "Your playlists, liked songs, history and recommendations",
        loading = loading,
        onBack = leave,
        onDone = if (ready) ({ finish() }) else null,
        unavailable = if (unavailable) {
            "Sign-in needs Android System WebView, which isn't working on this device. Update or turn it on in the " +
                "Play Store, or sign in on your phone and use Link a device to sign this one in."
        } else null,
    ) { webModifier ->
        AndroidView(
            modifier = webModifier,
            factory = { context ->
                val view = runCatching {
                    CookieManager.getInstance().setAcceptCookie(true)
                    WebView(context)
                }.onFailure {
                    android.util.Log.w("LoginScreen", "No WebView for sign-in", it)
                    unavailable = true
                    loading = false
                }.getOrNull() ?: return@AndroidView android.view.View(context)
                view.apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                    // Some phones are sent back to YouTube's own site (m.youtube.com) rather than
                    // YouTube Music once signed in, and the screen sat on YouTube's home page. The
                    // session is the same on any YouTube page: taken from there, and YouTube Music
                    // opened so its own cookies are set. Checked again for a few seconds, as the
                    // cookies can arrive just after the page says it has finished.
                    var sentToMusic = false
                    fun check(view: WebView, url: String?) {
                        if (gone.get() || finished) return
                        val host = url?.let { runCatching { android.net.Uri.parse(it).host }.getOrNull() }?.lowercase() ?: return
                        if (host != "youtube.com" && !host.endsWith(".youtube.com")) return
                        // The hand-over page from Google, which sets the new session: an older one can still be there.
                        if (runCatching { android.net.Uri.parse(url).path }.getOrNull()?.startsWith("/signin") == true) return
                        val cookie = CookieManager.getInstance().getCookie(MUSIC) ?: return
                        if (!AccountStore.hasSession(cookie)) return
                        if (host != "music.youtube.com") {
                            if (!sentToMusic) { sentToMusic = true; view.loadUrl("$MUSIC/") }
                            return
                        }
                        finish()
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
                            if (!gone.get()) {
                                loading = true
                                lookForSession()
                            }
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            if (gone.get()) return
                            loading = false
                            lookForSession()
                            check(view, url)
                            for (wait in listOf(1_000L, 2_500L, 5_000L)) main.postDelayed({
                                if (!gone.get()) {
                                    lookForSession()
                                    check(view, view.url)
                                }
                            }, wait)
                        }

                        // YouTube's pages change address without loading a new page.
                        override fun doUpdateVisitedHistory(view: WebView, url: String?, isReload: Boolean) {
                            if (!gone.get()) {
                                lookForSession()
                                check(view, url)
                            }
                        }
                    }
                    loadUrl(signInUrl(addAccount))
                    web.set(this)
                }
            },
            // Taken down only once it's off the screen: destroying it while still attached,
            // as leaving the page did, crashed some WebView versions on the way back.
            onRelease = { view ->
                gone.set(true)
                web.set(null)
                (view as? WebView)?.run {
                    stopLoading()
                    onPause()
                    webViewClient = WebViewClient()
                    (parent as? android.view.ViewGroup)?.removeView(this)
                    // Well after the page has gone: the frosted bars draw a copy of what's under
                    // them, and a frame still holding the page's last picture must never draw a
                    // WebView already destroyed. Never inside one of its own callbacks either.
                    main.postDelayed({ runCatching { destroy() } }, DESTROY_AFTER_MS)
                }
            },
        )
    }
}

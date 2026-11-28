package com.grayguava.legato.library.account

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class AccountStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = context.getSharedPreferences("account", Context.MODE_PRIVATE)

    @After fun tearDown() {
        AccountStore.signOut()
        AccountStore.clearLocal()
    }

    @Test
    fun savedProfileShowsAsSoonAsTheAppStarts() {
        // What a signed-in run leaves behind; the next start may have no network yet.
        prefs.edit().putString("cookie", "SAPISID=abc; HSID=def")
            .putString("profile_name", "Shiv").putString("profile_email", "shiv@example.com")
            .putString("profile_photo", "https://example.com/me.jpg").commit()
        AccountStore.init(context)
        assertTrue(AccountStore.signedIn.value)
        assertEquals("Shiv", AccountStore.account.value?.name)
        assertEquals("shiv@example.com", AccountStore.account.value?.email)
    }

    @Test
    fun signingOutForgetsTheSavedProfile() {
        prefs.edit().putString("cookie", "SAPISID=abc").putString("profile_name", "Shiv").commit()
        AccountStore.init(context)
        AccountStore.signOut()
        assertNull(AccountStore.account.value)
        assertNull(prefs.getString("profile_name", null))
    }

    @Test
    fun sessionKeyKeepsOnlyWhatNamesTheSession() {
        assertEquals(
            "SAPISID=abc;__Secure-3PAPISID=def",
            AccountStore.sessionKey("SAPISID=abc; NID=rotating; __Secure-3PAPISID=def"),
        )
    }

    @Test
    fun aCookieWithoutSessionCookiesHasNoKey() {
        assertNull(AccountStore.sessionKey("NID=rotating; SIDCC=other"))
    }

    @Test
    fun signingOutOneAccountKeepsTheOthers() {
        AccountStore.signIn("SAPISID=abc; HSID=def")
        val firstId = AccountStore.accounts.value.first().id
        AccountStore.signIn("SAPISID=xyz; HSID=uvw")
        val secondId = AccountStore.accounts.value.last().id
        AccountStore.signOut(firstId)
        assertEquals(listOf(secondId), AccountStore.accounts.value.map { it.id })
        assertTrue(AccountStore.signedIn.value)
    }

    @Test
    fun theLocalProfileWinsOverTheGoogleOne() {
        signedInGoogle()
        AccountStore.updateLocal { it.copy(name = "Legato", photo = "file:///local.png") }
        val shown = runBlocking { AccountStore.display.first { it?.name == "Legato" } }
        assertEquals("file:///local.png", shown?.thumbnailUrl)
        assertEquals("shiv@example.com", shown?.email)
        // The Google profile itself stays as it was: its email keys the library caches.
        assertEquals("Shiv", AccountStore.account.value?.name)
    }

    @Test
    fun aLocalNameKeepsTheGooglePhoto() {
        signedInGoogle()
        AccountStore.updateLocal { LocalProfile(name = "Legato") }
        val shown = runBlocking { AccountStore.display.first { it?.name == "Legato" } }
        assertEquals("https://example.com/me.jpg", shown?.thumbnailUrl)
    }

    @Test
    fun withoutALocalProfileTheGoogleOneShows() {
        signedInGoogle()
        val shown = runBlocking { AccountStore.display.first { it != null } }
        assertEquals("Shiv", shown?.name)
    }

    @Test
    fun theToggleHandsTheDisplayBackToGoogle() {
        signedInGoogle()
        AccountStore.updateLocal { it.copy(name = "Legato") }
        AccountStore.updateLocal { it.copy(useGoogleDetails = true) }
        val shown = runBlocking { AccountStore.display.first { it?.name == "Shiv" } }
        assertEquals("Shiv", shown?.name)
    }

    @Test
    fun theToggleWithNobodySignedInKeepsShowingTheLocalProfile() {
        AccountStore.updateLocal { it.copy(name = "Legato") }
        AccountStore.updateLocal { it.copy(useGoogleDetails = true) }
        val shown = runBlocking { AccountStore.display.first { it?.name == "Legato" } }
        assertEquals("Legato", shown?.name)
    }

    @Test
    fun hidingTheNameKeepsThePhoto() {
        signedInGoogle()
        AccountStore.updateLocal { it.copy(name = "Legato", hideName = true) }
        val shown = runBlocking { AccountStore.display.first { it?.thumbnailUrl == "https://example.com/me.jpg" } }
        assertEquals("", shown?.name)
    }

    @Test
    fun hidingTheNameAloneSticksAndHidesTheGoogleName() {
        signedInGoogle()
        AccountStore.updateLocal { it.copy(hideName = true) }
        assertEquals(true, AccountStore.local.value?.hideName)
        val shown = runBlocking { AccountStore.display.first { it?.thumbnailUrl == "https://example.com/me.jpg" } }
        assertEquals("", shown?.name)
    }

    @Test
    fun hidingTheNameAlsoHidesTheGoogleName() {
        signedInGoogle()
        AccountStore.updateLocal { it.copy(useGoogleDetails = true, hideName = true) }
        val shown = runBlocking { AccountStore.display.first { it?.thumbnailUrl == "https://example.com/me.jpg" } }
        assertEquals("", shown?.name)
    }

    @Test
    fun theLocalProfileSurvivesARestart() {
        AccountStore.init(context)
        AccountStore.updateLocal { it.copy(name = "Legato") }
        AccountStore.init(context)
        assertEquals("Legato", AccountStore.local.value?.name)
    }

    @Test
    fun clearingTheLocalProfileLeavesGoogleSignedIn() {
        signedInGoogle()
        AccountStore.updateLocal { it.copy(name = "Legato") }
        AccountStore.clearLocal()
        assertNull(AccountStore.local.value)
        assertTrue(AccountStore.signedIn.value)
        val shown = runBlocking { AccountStore.display.first { it?.name == "Shiv" } }
        assertEquals("https://example.com/me.jpg", shown?.thumbnailUrl)
    }

    @Test
    fun aPickedPhotoIsCopiedIntoAppStorage() {
        AccountStore.init(context)
        val picked = File(context.cacheDir, "picked.png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        AccountStore.setLocalPhoto(Uri.fromFile(picked))
        val kept = awaitPhoto()
        assertEquals(File(context.filesDir, "profile").absolutePath, File(kept).parent)
        assertEquals(3, File(kept).length())
    }

    @Test
    fun replacingThePhotoDeletesTheOldCopy() {
        AccountStore.init(context)
        val picked = File(context.cacheDir, "picked.png").apply { writeBytes(byteArrayOf(1)) }
        AccountStore.setLocalPhoto(Uri.fromFile(picked))
        val first = awaitPhoto()
        picked.writeBytes(byteArrayOf(2))
        AccountStore.setLocalPhoto(Uri.fromFile(picked))
        val second = runBlocking { AccountStore.local.first { it?.photo != first }?.photo!! }
        assertTrue(!File(first).exists())
        assertTrue(File(second).exists())
    }

    @Test
    fun clearingTheLocalProfileDeletesItsPhoto() {
        AccountStore.init(context)
        val picked = File(context.cacheDir, "picked.png").apply { writeBytes(byteArrayOf(1)) }
        AccountStore.setLocalPhoto(Uri.fromFile(picked))
        val kept = awaitPhoto()
        AccountStore.clearLocal()
        assertTrue(!File(kept).exists())
    }

    private fun awaitPhoto(): String =
        runBlocking { AccountStore.local.first { it?.photo != null }?.photo!! }

    private fun signedInGoogle() {
        prefs.edit().putString("cookie", "SAPISID=abc; HSID=def")
            .putString("profile_name", "Shiv").putString("profile_email", "shiv@example.com")
            .putString("profile_photo", "https://example.com/me.jpg").commit()
        AccountStore.init(context)
    }
}

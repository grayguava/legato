package com.grayguava.legato.library

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.base.model.LIKED_MUSIC_ID
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.library.account.AccountStore
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A pushed like or unlike shows where it belongs until the account's list agrees with it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class LikedSyncConfirmTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    private fun song(id: String) = Song(id, "Song $id", "Artist", null)

    private fun document(pending: String) = Json.parseToJsonElement(
        """{"pendingLikes":[$pending]}""",
    )

    private fun pending(id: String, liked: Boolean) =
        """{"ref":{"videoId":"$id","title":"Song $id","artist":"Artist"},"liked":$liked,"account":"guest","pushed":true}"""

    private fun cache(vararg ids: String) {
        LibraryCache.save(
            Collection(LIKED_MUSIC_ID, "Liked Music", "Auto playlist", null, ids.map(::song)),
            LibraryCache.owner(),
        )
    }

    @Before fun setUp() {
        AccountStore.signOut()
        LibraryCache.init(context)
        LibraryStore.setSyncLikes(false)
        LibraryStore.importJson(Json.parseToJsonElement("{}"))
        cache()
        LibraryStore.setSyncLikes(true)
    }

    @After fun tearDown() {
        LibraryStore.setSyncLikes(false)
        LibraryStore.importJson(Json.parseToJsonElement("{}"))
        AccountStore.signOut()
    }

    @Test fun aPushedLikeStaysOnThePhoneUntilTheListHasIt() {
        LibraryStore.importJson(document(pending("a", liked = true)))
        LibraryStore.confirmPendingLikes()
        assertTrue(LibraryStore.localLikedSongs.value.any { it.videoId == "a" })

        cache("a")
        LibraryStore.confirmPendingLikes()
        assertTrue(LibraryStore.pendingLikes.value.isEmpty())
        assertTrue(LibraryStore.liked.value.any { it.videoId == "a" })
    }

    @Test fun aPushedUnlikeStaysHiddenUntilTheListLacksIt() {
        cache("a")
        LibraryStore.importJson(document(pending("a", liked = false)))
        LibraryStore.confirmPendingLikes()
        assertFalse(LibraryStore.liked.value.any { it.videoId == "a" })

        cache()
        LibraryStore.confirmPendingLikes()
        assertTrue(LibraryStore.pendingLikes.value.isEmpty())
        assertFalse(LibraryStore.liked.value.any { it.videoId == "a" })
    }

    @Test fun disablingSyncLeavesTheAccountListOnItsOwnTab() {
        cache("b")
        LibraryStore.importJson(Json.parseToJsonElement("{}"))
        LibraryStore.setSyncLikes(false)
        assertEquals(emptyList<String>(), LibraryStore.localLikedSongs.value.map { it.videoId })
    }
}

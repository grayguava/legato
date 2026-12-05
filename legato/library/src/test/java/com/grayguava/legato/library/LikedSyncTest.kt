package com.grayguava.legato.library

import com.grayguava.legato.base.model.Song
import com.grayguava.legato.settings.AppSettings
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LikedSyncTest {
    private fun song(id: String) = Song(id, "Song $id", "Artist", null)
    private fun likedIds() = LibraryStore.liked.value.map { it.videoId }

    @Before fun reset() {
        LibraryStore.setSyncLikes(false)
        LibraryStore.importJson(Json.parseToJsonElement("{}"))
    }

    @After fun clear() {
        LibraryStore.setSyncLikes(false)
        LibraryStore.importJson(Json.parseToJsonElement("{}"))
    }

    @Test fun syncOffLikesStayLocal() {
        LibraryStore.setLiked(song("a"), true)
        assertEquals(listOf("a"), likedIds())
        LibraryStore.setLiked(song("a"), false)
        assertEquals(emptyList<String>(), likedIds())
    }

    @Test fun syncOnLikesQueueInsteadOfCopying() {
        LibraryStore.setSyncLikes(true)
        LibraryStore.setLiked(song("a"), true)
        assertTrue(LibraryStore.isLiked("a"))
        assertEquals(listOf("a"), likedIds())
        LibraryStore.setLiked(song("a"), false)
        assertFalse(LibraryStore.isLiked("a"))
        assertEquals(emptyList<String>(), likedIds())
    }

    @Test fun enablingSyncMigratesLocalLikesAndDisablingKeepsThem() {
        LibraryStore.setLiked(song("a"), true)
        LibraryStore.setSyncLikes(true)
        assertEquals(listOf("a"), likedIds())
        LibraryStore.setSyncLikes(false)
        assertEquals(listOf("a"), likedIds())
        assertTrue(AppSettings.library.value.syncLikes.not())
    }

    @Test fun localFilesStayLocalWhenSyncIsOn() {
        LibraryStore.setSyncLikes(true)
        LibraryStore.setLiked(song("local:1"), true)
        assertEquals(listOf("local:1"), likedIds())
        LibraryStore.setSyncLikes(false)
        assertEquals(listOf("local:1"), likedIds())
    }

    @Test fun dislikingRemovesFromLikedAtOnce() {
        LibraryStore.setLiked(song("a"), true)
        LibraryStore.dislike(song("a"))
        assertEquals(emptyList<String>(), likedIds())
        assertTrue(LibraryStore.isDisliked("a"))
    }

    @Test fun dislikingRemovesFromLikedAtOnceWithSyncOn() {
        LibraryStore.setSyncLikes(true)
        LibraryStore.setLiked(song("a"), true)
        assertEquals(listOf("a"), likedIds())
        LibraryStore.dislike(song("a"))
        assertEquals(emptyList<String>(), likedIds())
        assertTrue(LibraryStore.isDisliked("a"))
    }

    @Test fun unlikingLeavesATombstoneWhileSyncIsOff() {
        LibraryStore.setLiked(song("a"), true)
        LibraryStore.setLiked(song("a"), false)
        assertEquals(emptyList<String>(), likedIds())
        // The unlike is remembered against the account's list, so the thumb
        // page can hide the song at once even before any push happens.
        assertTrue(LibraryStore.pendingLikes.value.any { it.ref.videoId == "a" && !it.liked })
        LibraryStore.setLiked(song("a"), true)
        assertTrue(LibraryStore.pendingLikes.value.none { it.ref.videoId == "a" && !it.liked })
        assertEquals(listOf("a"), likedIds())
    }
}

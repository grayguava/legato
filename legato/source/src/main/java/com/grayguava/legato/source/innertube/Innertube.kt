package com.grayguava.legato.source.innertube

import com.grayguava.legato.source.legatoSourceLogger
import com.grayguava.legato.source.sourcegatoHttp
import com.grayguava.legato.base.model.LikeStatus
import com.grayguava.legato.base.model.PlaylistPrivacy
import com.grayguava.sourcegato.api.browse.LikeStatus as SourceLikeStatus
import com.grayguava.sourcegato.api.browse.PlaylistPrivacy as SourcePlaylistPrivacy
import com.grayguava.sourcegato.youtube.Innertube as SourceInnertube
import com.grayguava.sourcegato.youtube.PlayerClient
import kotlinx.serialization.json.JsonObject

/**
 * Legato's entry point to YouTube: sourcegato's [SourceInnertube] instance,
 * held once per process over the shared Http. Every call delegates; the
 * session cookie is Legato's to store (it sets [cookie] on sign-in and
 * account switch), everything else about the session lives upstream.
 */
public object Innertube {

    public val client: SourceInnertube = SourceInnertube(sourcegatoHttp, legatoSourceLogger)

    public typealias UnplayableException = SourceInnertube.UnplayableException
    public typealias NotSignedInException = SourceInnertube.NotSignedInException
    public typealias PlaybackTracking = SourceInnertube.PlaybackTracking
    public typealias ChannelSelection = SourceInnertube.ChannelSelection

    public var regionOverride: String?
        get() = client.regionOverride
        set(value) { client.regionOverride = value }

    public val currentRegion: String get() = client.currentRegion
    public val currentLanguage: String get() = client.currentLanguage

    public var cookie: String?
        get() = client.cookie
        set(value) { client.cookie = value }

    public suspend fun ensureVisitorData(refresh: Boolean = false): String? =
        client.ensureVisitorData(refresh)

    public fun selectChannel(pageId: String?, dataSyncId: String?, authUser: String? = null) {
        client.selectChannel(pageId, dataSyncId, authUser)
    }

    public suspend fun ensureSessionScope(): Unit = client.ensureSessionScope()

    public suspend fun browse(browseId: String, params: String? = null): JsonObject =
        client.browse(browseId, params)

    public suspend fun charts(country: String?): JsonObject = client.charts(country)

    public suspend fun browseContinuation(token: String): JsonObject =
        client.browseContinuation(token)

    public suspend fun accountMenu(): JsonObject = client.accountMenu()

    public suspend fun accountsList(): JsonObject = client.accountsList()

    public suspend fun accountSwitcher(): JsonObject = client.accountSwitcher()

    public suspend fun next(videoId: String): JsonObject = client.next(videoId)

    public suspend fun mixQueue(playlistId: String): JsonObject = client.mixQueue(playlistId)

    public suspend fun transcript(videoId: String): JsonObject = client.transcript(videoId)

    public suspend fun search(query: String, params: String? = null): JsonObject =
        client.search(query, params)

    public suspend fun searchSuggestions(input: String): JsonObject =
        client.searchSuggestions(input)

    public suspend fun searchTypeahead(query: String): JsonObject =
        client.searchTypeahead(query)

    public suspend fun player(
        videoId: String,
        client: PlayerClient,
        signatureTimestamp: Int? = null,
        authenticated: Boolean = false,
    ): JsonObject = this.client.player(videoId, client, signatureTimestamp, authenticated)

    public suspend fun playbackTracking(videoId: String, signatureTimestamp: Int?): PlaybackTracking? =
        client.playbackTracking(videoId, signatureTimestamp)

    public suspend fun pingPlayback(baseUrl: String, cpn: String, allowed: () -> Boolean = { true }): Int =
        client.pingPlayback(baseUrl, cpn, allowed)

    public suspend fun pingWatchtime(baseUrl: String, cpn: String, seconds: Long, final: Boolean = false, allowed: () -> Boolean = { true }): Int =
        client.pingWatchtime(baseUrl, cpn, seconds, final, allowed)

    public suspend fun pingAtr(baseUrl: String, cpn: String, allowed: () -> Boolean = { true }): Int =
        client.pingAtr(baseUrl, cpn, allowed)

    public suspend fun rate(videoId: String, status: LikeStatus): Unit =
        client.rate(videoId, SourceLikeStatus.valueOf(status.name))

    public suspend fun setSubscribed(channelId: String, subscribed: Boolean): Unit =
        client.setSubscribed(channelId, subscribed)

    public suspend fun createPlaylist(
        title: String,
        privacy: PlaylistPrivacy,
        description: String? = null,
        videoIds: List<String> = emptyList(),
    ): String = client.createPlaylist(title, SourcePlaylistPrivacy.valueOf(privacy.name), description, videoIds)

    public suspend fun deletePlaylist(playlistId: String): Unit = client.deletePlaylist(playlistId)

    public suspend fun addToPlaylist(playlistId: String, videoIds: List<String>): Map<String, String> =
        client.addToPlaylist(playlistId, videoIds)

    public suspend fun removeFromPlaylist(playlistId: String, entries: List<Pair<String, String>>): Unit =
        client.removeFromPlaylist(playlistId, entries)

    public suspend fun renamePlaylist(playlistId: String, title: String): Unit =
        client.renamePlaylist(playlistId, title)

    public suspend fun setPlaylistPrivacy(playlistId: String, privacy: PlaylistPrivacy): Unit =
        client.setPlaylistPrivacy(playlistId, SourcePlaylistPrivacy.valueOf(privacy.name))

    public suspend fun movePlaylistItem(playlistId: String, setVideoId: String, successorSetVideoId: String?): Unit =
        client.movePlaylistItem(playlistId, setVideoId, successorSetVideoId)
}

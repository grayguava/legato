package com.grayguava.legato.settings

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.edit
import com.grayguava.legato.base.Http
import com.grayguava.legato.base.update.Release
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * Stream quality ceilings [StreamResolver][com.grayguava.legato.source.innertube.StreamResolver]
 * ranks YouTube's formats against. YouTube's audio is lossy: Opus at about
 * 130-160 kbps is the best most accounts get, AAC 256 only with Premium.
 * [LOSSLESS] lifts the ceiling entirely: it is the only rung that lets an
 * addon serve a bit-exact copy (verified from the stream itself), falling
 * back to YouTube's best rung when no addon has the recording.
 */
@Serializable(with = AudioQualitySerializer::class)
public enum class AudioQuality(public val label: String, public val summary: String, public val maxKbps: Int) {
    LOW("Low", "About 64 kbps", 64),
    NORMAL("Normal", "About 128 kbps", 128),
    HIGH("High", "The best YouTube gives you, AAC 256 with Premium", 256),
    LOSSLESS("Lossless", "Bit-exact from an addon when it has it, best YouTube if not", Int.MAX_VALUE),
}

/**
 * Reads a saved rung that a later version dropped ("MAX", the old 256 kbps
 * rung High now carries) as High, so an older save upgrades in place instead
 * of resetting the rest.
 */
public object AudioQualitySerializer : kotlinx.serialization.KSerializer<AudioQuality> {
    override val descriptor: kotlinx.serialization.descriptors.SerialDescriptor =
            kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
        "AudioQuality", kotlinx.serialization.descriptors.PrimitiveKind.STRING,
    )
    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): AudioQuality =
        runCatching { AudioQuality.valueOf(decoder.decodeString()) }.getOrDefault(AudioQuality.HIGH)
    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: AudioQuality): Unit =
        encoder.encodeString(value.name)
}

/** How many song fetches may run at once: the download gate's width. */
@Serializable
public enum class ParallelDownloads(public val label: String, public val count: Int) {
    ZERO("0", 0),
    TWO("2", 2),
    FOUR("4", 4),
    SIX("6", 6),
    EIGHT("8", 8),
}

/** Reverb presets map onto android.media.audiofx.PresetReverb's. */
@Serializable
public enum class ReverbLevel(public val label: String, public val preset: Short) {
    OFF("Off", 0),
    SMALL_ROOM("Small room", 1),
    MEDIUM_ROOM("Room", 2),
    LARGE_ROOM("Large room", 3),
    MEDIUM_HALL("Hall", 4),
    LARGE_HALL("Large hall", 5),
    PLATE("Plate", 6),
}

@Serializable
public data class SoundSettings(
    val speed: Float = 1f,
    val pitch: Float = 1f,
    val reverb: ReverbLevel = ReverbLevel.OFF,
    /** 0..1000; drives the low-shelf in [DspAudioProcessor][com.grayguava.legato.audio.playback.dsp.DspAudioProcessor]. */
    val bassBoost: Int = 0,
    /** The sound circling around the listener's head. */
    val eightD: EightD = EightD.OFF,
    /** The sound travelling all round the listener, above and below too; takes over from [eightD]. */
    val space: Space3DSpeed = Space3DSpeed.OFF,
    /** The master switch in Settings → Tone → Remix. Off means none of the fields above are applied. */
    val enabled: Boolean = false,
)

/** How fast 8D audio circles: once around in this many seconds. */
@Serializable
public enum class EightD(public val label: String, public val periodSeconds: Float) {
    OFF("Off", 0f),
    SLOW("Slow", 16f),
    MEDIUM("Medium", 10f),
    FAST("Fast", 6f),
}

/** How fast 3D sound goes round: once in this many seconds, tipping over and under every few turns. */
@Serializable
public enum class Space3DSpeed(public val label: String, public val periodSeconds: Float) {
    OFF("Off", 0f),
    SLOW("Slow", 14f),
    MEDIUM("Medium", 9f),
    FAST("Fast", 5f),
}

/** One-tap remixes. Speed and pitch move together, as on a turntable. */
public enum class RemixPreset(public val label: String, public val sound: SoundSettings) {
    NORMAL("Normal", SoundSettings()),
    SLOWED_REVERB("Slowed + reverb", SoundSettings(0.82f, 0.82f, ReverbLevel.LARGE_HALL)),
    NIGHTCORE("Nightcore", SoundSettings(1.25f, 1.25f)),
    SPED_UP("Sped up", SoundSettings(1.15f, 1.15f)),
    DAYCORE("Daycore", SoundSettings(0.9f, 0.9f, ReverbLevel.MEDIUM_ROOM)),
    VAPORWAVE("Vaporwave", SoundSettings(0.75f, 0.75f, ReverbLevel.PLATE)),
    BASS_BOOSTED("Bass boosted", SoundSettings(bassBoost = 800)),
    EIGHT_D("8D", SoundSettings(eightD = EightD.MEDIUM)),
    SPACE_3D("3D", SoundSettings(space = Space3DSpeed.MEDIUM)),
    ;

    public companion object {
        public fun matching(sound: SoundSettings): RemixPreset? =
            entries.firstOrNull { it.sound == sound.copy(enabled = false) }
    }
}

/** Band centres for the 7-band equalizer, in Hz. */
/** Band centres for the 15-band equalizer: the ISO 2/3-octave series, in Hz. */
public val EQ_BANDS_HZ: List<Float> = listOf(25f, 40f, 63f, 100f, 160f, 250f, 400f, 630f, 1_000f, 1_600f, 2_500f, 4_000f, 6_300f, 10_000f, 16_000f)

/** The seven bands older versions saved, kept to carry those curves over. */
private val SEVEN_BAND_HZ = listOf(60f, 150f, 400f, 1_000f, 2_400f, 6_000f, 15_000f)

/**
 * [gains] at [from] frequencies, redrawn at [EQ_BANDS_HZ] by interpolating
 * on a log-frequency axis, flat beyond the ends.
 */
public fun resampleBands(gains: List<Float>, from: List<Float> = SEVEN_BAND_HZ): List<Float> {
    if (gains.size == EQ_BANDS_HZ.size && from.size != gains.size) return gains
    val points = from.zip(gains).sortedBy { it.first }
    if (points.isEmpty()) return List(EQ_BANDS_HZ.size) { 0f }
    return EQ_BANDS_HZ.map { f ->
        val x = kotlin.math.ln(f)
        when {
            f <= points.first().first -> points.first().second
            f >= points.last().first -> points.last().second
            else -> {
                val hi = points.indexOfFirst { it.first >= f }
                val (f0, g0) = points[hi - 1]
                val (f1, g1) = points[hi]
                val t = (x - kotlin.math.ln(f0)) / (kotlin.math.ln(f1) - kotlin.math.ln(f0))
                (g0 + (g1 - g0) * t).let { (it * 10).toInt() / 10f }
            }
        }
    }
}

@Serializable
public data class EqualizerSettings(
    val enabled: Boolean = false,
    /** Gain per band in dB, -12..12, one per [EQ_BANDS_HZ]. */
    val bands: List<Float> = List(15) { 0f },
    val preampDb: Float = 0f,
    /** Tone controls: shelves at 120 Hz and 8 kHz, dB. */
    val bassDb: Float = 0f,
    val trebleDb: Float = 0f,
    /** -1 (left only) .. 1 (right only). */
    val balance: Float = 0f,
    /**
     * A correction for the listener's headphones from AutoEq. Runs on its own,
     * whether or not the equalizer above is on.
     */
    val headphone: HeadphoneEq? = null,
)

/** One AutoEq parametric profile: its preamp and filters, as published. */
@Serializable
public data class HeadphoneEq(
    val name: String,
    /** Who measured it, e.g. "oratory1990". */
    val source: String,
    val preampDb: Float,
    val filters: List<ParametricFilter>,
)

@Serializable
public data class ParametricFilter(val type: FilterType, val freqHz: Float, val gainDb: Float, val q: Float)

@Serializable
public enum class FilterType { PEAK, LOW_SHELF, HIGH_SHELF }

/** Where a preset sits on the equalizer page. */
public enum class EqGroup(public val label: String) { SIGNATURE("Signature"), SITUATION("For the moment"), GENRE("Genres") }

/**
 * Curves for the 15 bands. Gentle on purpose (no more than about 6 dB): the
 * equalizer takes the biggest boost back off the input, so a steep curve
 * mostly makes everything quieter. Matched by its bands.
 */
public enum class EqPreset(public val label: String, public val bands: List<Float>, public val summary: String = "", public val group: EqGroup = EqGroup.GENRE) {
    FLAT("Flat", List(15) { 0f }, "The song as mastered", EqGroup.SIGNATURE),
    /** Deep, clean lows and open highs. */
    STUDIO("Studio", listOf(2.6f, 2.8f, 2.2f, 0.6f, -1.8f, -2.6f, -1.2f, 0f, 1.2f, 2.4f, 3.6f, 4.0f, 4.2f, 4.5f, 4.8f), "Firm lows, clear mids, open top", EqGroup.SIGNATURE),
    HIFI("Hi-Fi", listOf(2.5f, 2.2f, 1.6f, 0.8f, 0f, -0.6f, -0.8f, -0.4f, 0f, 0.4f, 1f, 1.6f, 2f, 2.4f, 2.6f), "A gentle smile: a touch more weight and sparkle", EqGroup.SIGNATURE),
    WARM("Warm", resampleBands(listOf(3f, 2f, 1f, 0f, -1f, -2f, -2f)), "Rounder, softer highs", EqGroup.SIGNATURE),
    BRIGHT("Bright", resampleBands(listOf(-1f, 0f, 0f, 1f, 2f, 4f, 5f)), "More detail and presence", EqGroup.SIGNATURE),
    TREBLE_AIR("Air", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0.5f, 1f, 2f, 3f, 4.5f, 5.5f), "Shimmer above 10 kHz, nothing else touched", EqGroup.SIGNATURE),
    LATE_NIGHT("Late night", listOf(5f, 4.5f, 3.5f, 2f, 0.5f, -0.5f, -1f, -1f, -0.5f, 0f, 0.5f, 1.5f, 2.5f, 3f, 3f), "Full sound at low volume, as ears hear less bass and treble when it's quiet", EqGroup.SITUATION),
    LOUDNESS("Loudness", resampleBands(listOf(5f, 3f, 0f, -1f, 0f, 3f, 4f)), "Punchy lows and highs for noisy places", EqGroup.SITUATION),
    PHONE_SPEAKER("Phone speaker", listOf(-6f, -6f, -3f, 1f, 2.5f, 2f, 1f, 0f, 0f, 1f, 2f, 2f, 1f, 0.5f, 0f), "Leaves out bass a small speaker can't play, so it doesn't rattle", EqGroup.SITUATION),
    CAR("Car", listOf(3f, 3f, 2.5f, 1f, 0f, -1f, -1f, 0f, 0.5f, 1f, 1.5f, 2f, 2f, 1.5f, 1f), "Lows and clarity that carry over road noise", EqGroup.SITUATION),
    SPEECH("Speech", listOf(-6f, -5f, -3f, -1f, 0f, 0.5f, 1f, 1.5f, 2f, 3f, 3f, 2f, 0f, -1f, -2f), "Podcasts and talk: voices forward, rumble gone", EqGroup.SITUATION),
    VOCAL_CLARITY("Vocal clarity", listOf(-1.5f, -1.5f, -1f, -0.5f, 0f, -0.5f, 0f, 1f, 2f, 3f, 3f, 2f, 1f, 0.5f, 0f), "Singers step out of the mix", EqGroup.SITUATION),
    BASS("Bass", resampleBands(listOf(6f, 4f, 1f, 0f, 0f, 0f, 0f)), "More low end", EqGroup.GENRE),
    DEEP_BASS("Deep bass", listOf(6f, 5.5f, 4.5f, 3f, 1.5f, 0f, -1f, -1f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), "Sub-bass you feel", EqGroup.GENRE),
    HIPHOP("Hip-hop", listOf(5f, 5f, 4f, 2.5f, 0.5f, -1f, -1.5f, -1f, 0f, 1f, 1.5f, 1f, 1.5f, 2f, 2f), "Heavy kick, clear vocals", EqGroup.GENRE),
    VOCAL("Vocal", resampleBands(listOf(-2f, -1f, 1f, 3f, 3f, 1f, 0f)), "Warm, forward voices", EqGroup.GENRE),
    ROCK("Rock", listOf(4f, 4f, 3.5f, 2.5f, 1f, -0.5f, -1.5f, -1.5f, -0.5f, 1f, 2.5f, 3.5f, 4f, 4f, 4f), "Big drums, bite in the guitars", EqGroup.GENRE),
    POP("Pop", listOf(-1f, -0.5f, 0.5f, 1.5f, 2.5f, 3f, 2.5f, 1.5f, 0.5f, 0f, -0.5f, -0.5f, 0f, 0.5f, 1f), "Present, polished mids", EqGroup.GENRE),
    ELECTRONIC("Electronic", resampleBands(listOf(5f, 3f, 0f, -2f, 1f, 3f, 4f)), "Deep drops, crisp hats", EqGroup.GENRE),
    ACOUSTIC("Acoustic", resampleBands(listOf(3f, 2f, 1f, 1f, 2f, 2f, 1f)), "Natural body and string detail", EqGroup.GENRE),
    CLASSICAL("Classical", listOf(3f, 3f, 2.5f, 2f, 1f, 0f, 0f, 0f, 0f, 0f, 0f, -1f, -1.5f, -2f, -2.5f), "A hall's warmth, gentle highs", EqGroup.GENRE),
}

@Serializable
public data class PlaybackSettings(
    /** The sleep timer fades the music out over its last minutes instead of stopping it dead. */
    val sleepWindDown: Boolean = true,
    val wifiQuality: AudioQuality = AudioQuality.LOSSLESS,
    val mobileQuality: AudioQuality = AudioQuality.LOSSLESS,
    /** Quality ceiling for a download started on Wi-Fi. */
    val downloadWifiQuality: AudioQuality = AudioQuality.LOSSLESS,
    /** Quality ceiling for a download started on mobile data: smaller, not refused. */
    val downloadMobileQuality: AudioQuality = AudioQuality.LOSSLESS,
    /** How many songs may fetch at once: a playlist's worth of workers, throttled here. */
    val parallelDownloads: ParallelDownloads = ParallelDownloads.TWO,
    /**
     * Carry the signal to the output as 32-bit float. With float output on, the
     * decoder is asked for high-res PCM rather than 16-bit (Android 12+ FLAC
     * decoders oblige), so a 24-bit source keeps its precision to the mixer
     * instead of being cut to 16-bit at the decoder. Off by default: 16-bit PCM
     * is what every mixer takes without a fuss, and a device that plays nice
     * with float can turn it on.
     */
    val floatOutput: Boolean = false,
    val preferUsbDac: Boolean = true,
    /**
     * Slowly level every track toward the same loudness. Off by default: the
     * song as mastered, until someone asks for it.
     */
    val loudnessNormalization: Boolean = false,
    /**
     * Level songs on the phone's own speaker too. Off by default: there it
     * mostly turns loud masters down, and a small speaker needs the level.
     */
    val normalizeOnSpeaker: Boolean = false,
    /** Where normalization sets songs: below, at or above YouTube's reference level. */
    val volumeLevel: VolumeLevel = VolumeLevel.LOUD,
    val skipSilence: Boolean = false,
    /** Mid/side stereo widening. */
    val spatialAudio: Boolean = false,
    /** The "Clarity" tone curve in the app's DSP. */
    val clarity: Boolean = false,
    val autoplay: Boolean = true,
    /** Autoplay won't add anything already played or queued this session. */
    val noRepeatInSession: Boolean = false,
    /** Whose suggestions autoplay and Home's "Because you played" follow. */
    val recommender: Recommender = Recommender.YOUTUBE,
    val listeningHistoryTarget: com.grayguava.legato.settings.ListeningHistoryTarget = com.grayguava.legato.settings.ListeningHistoryTarget.YOUTUBE_MUSIC,
    val pauseListeningHistory: Boolean = false,
    /**
     * Smart shuffle can be chosen: the player's shuffle button gets a third
     * state, and a long press on a playlist or album's Shuffle starts it.
     * Plain shuffle never mixes anything in, so this is on by default; off
     * takes the extra state and the long press away.
     */
    val smartShuffle: Boolean = true,
    val stopOnTaskRemoved: Boolean = false,
    /** Buffer the next track and resolve its neighbours early, for instant skips. */
    val preloadUpcoming: Boolean = true,
    /** Swap to a clearly better stream mid-song when one turns up. */
    val qualityUpgrade: Boolean = true,
    /** Overlap the end of a song with the start of the next; 0 is off. */
    val crossfadeSeconds: Int = 0,
    /** Bit-perfect output to a USB DAC (Android 14+): no mixing, effects or resampling. */
    val bitPerfectUsb: Boolean = false,
    /** Let the phone's own effects (Dolby, SoundAlive, system EQ) process playback. */
    val systemEffects: Boolean = true,
    /** Pause when the media volume is turned all the way down, and resume when it comes back up. */
    val pauseAtZeroVolume: Boolean = false,
    /** Skip the non-music parts of music videos, from SponsorBlock. */
    val sponsorBlock: Boolean = true,
    /** SponsorBlock categories to skip, by API name. */
    val sponsorBlockCategories: Set<String> = DEFAULT_SPONSORBLOCK_CATEGORIES,
)

public val DEFAULT_SPONSORBLOCK_CATEGORIES: Set<String> = setOf("music_offtopic", "sponsor", "selfpromo", "interaction")

/** The glass layer the app draws: solid Material fills, or Apple's Liquid Glass (the only mode that blurs). */
@Serializable(with = GlassModeSerializer::class)
public enum class GlassMode {
    /** Fully static Material surfaces: solid fills, no blur anywhere. */
    MATERIAL,
    /** Apple's Liquid Glass (Android 13+): softly frosted, the edges bend and split the light, with a bright rim. */
    LIQUID,
}

/**
 * Reads a saved mode that a later version dropped ("DEFAULT" Dynamic blur
 * and "STATIC" both land on Material) as Material, so an older save upgrades
 * in place instead of resetting the rest.
 */
public object GlassModeSerializer : kotlinx.serialization.KSerializer<GlassMode> {
    override val descriptor: kotlinx.serialization.descriptors.SerialDescriptor =
            kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
        "GlassMode", kotlinx.serialization.descriptors.PrimitiveKind.STRING,
    )
    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): GlassMode =
        runCatching { GlassMode.valueOf(decoder.decodeString()) }.getOrDefault(GlassMode.MATERIAL)
    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: GlassMode): Unit =
        encoder.encodeString(value.name)
}

@Serializable
public data class InterfaceSettings(
    /** Playlists pinned to the top of Library, first pinned first: a local playlist's id, or a YouTube Music browse id. */
    val pinnedPlaylists: List<String> = emptyList(),
    val reduceAnimation: Boolean = false,
    val hideVolumeBar: Boolean = false,
    val hideSongStatus: Boolean = false,
    /** Show the current lyric above the controls, independently of the player layout. */
    val lyricsPreview: Boolean = true,
    val syncedLyrics: Boolean = true,
    val blurLyrics: Boolean = false,
    /** On the lyrics view, the controls slide away after a few seconds untouched, leaving the lyrics. */
    val lyricsFocus: Boolean = true,
    val statsForNerds: Boolean = false,
    val recentsAsGrid: Boolean = false,
    /** Apple's Liquid Glass on Android 13+; the app's smoke glass otherwise. */
    val liquidGlass: Boolean = false,
    /** The chosen glass layer; null in saves made before the three-way choice, where the old flags decide. */
    val glassModeChoice: GlassMode? = null,
    /** Liquid Glass without the lens bend: a wider frost instead, for phones that can't spare the shader. */
    val glassPerformance: Boolean = false,
    /** While the seek bar is dragged, the lyric line at that point shows above the finger. */
    val lyricScrubPreview: Boolean = true,
    /** Sharp album covers from Apple Music, Deezer or the Cover Art Archive in the player. */
    val albumCovers: Boolean = true,
    /** Pages blur and fade out as they scroll under the status and navigation bars. */
    val frostedTopEdge: Boolean = true,
    /** High performance mode: ask for a fast refresh rate while the app is open. */
    val highRefreshRate: Boolean = false,
    /** The rate high performance mode asks for, in Hz; 0 for the screen's fastest. */
    val refreshRateHz: Int = 0,
    /** On wide windows (tablets, unfolded phones, phones on their side): the tabs in a rail and pages in a readable column. */
    val wideLayout: Boolean = true,
    /** On large screens, the player stays docked beside the page while a song is loaded. */
    val sidePlayer: Boolean = true,
    /** Your top songs play behind the Wrapped story; off is its mute button, kept for next time. */
    val wrappedMusic: Boolean = true,
) {
    /**
     * The glass layer the app draws: the saved choice, or the old
     * [liquidGlass] flag for saves made before it existed.
     */
    public val glassMode: GlassMode
        get() = glassModeChoice ?: if (liquidGlass) GlassMode.LIQUID else GlassMode.MATERIAL

    /** The same settings with [mode] chosen; the old flag follows so older versions read the same choice. */
    public fun withGlassMode(mode: GlassMode): InterfaceSettings = copy(
        glassModeChoice = mode,
        liquidGlass = mode == GlassMode.LIQUID,
    )
}

/**
 * The app's own updates: whether it looks for one at startup, what the last
 * look found, and the version whose offer was put off.
 */
@Serializable
public data class UpdateSettings(
    /** Look for a newer release when the app starts. */
    val checkOnStartup: Boolean = true,
    /** The version whose Home offer was put off: it stays quiet until a newer one. */
    val postponedVersion: Int = 0,
    /** When the last look finished, in epoch milliseconds. */
    val lastCheckedAt: Long = 0L,
    /** The newer release the last look found, kept so a restart needn't ask again. */
    val found: Release? = null,
    /** The version this app last started on, so a launch after an update can be told from a fresh install. */
    val lastRunVersion: String = "",
    /** The version whose notes are waiting to be shown; cleared once they are, kept across launches until then. */
    val pendingNotesVersion: String = "",
)

@Serializable
public data class LibrarySettings(
    val songCacheMb: Int = 1024,
    /**
     * Keep the lyrics of cached songs on disk with their audio, so a song
     * kept for offline play still shows its words with no connection. They
     * live in the audio's own metadata, so eviction and "Clear song cache"
     * take them too.
     */
    val keepLyrics: Boolean = true,
    /** Leave out songs and albums marked explicit; see [com.grayguava.legato.settings.ContentFilter]. */
    val hideExplicit: Boolean = false,
    /**
     * Whether Library's "On device" shelf shows the Cached songs folder: the
     * YouTube Music tracks the song cache is holding. On by default now, since
     * it's the user's own cache and easy to find in Settings.
     */
    val showCachedSongs: Boolean = true,
    /**
     * Likes live on YouTube Music: liking rates the track there with no local
     * copy kept, and the account's Liked Music is the liked list. Off, likes
     * are this phone's own list, as they were.
     */
    val syncLikes: Boolean = false,
    /** Playlists as rows instead of cover cards, on Library and in All playlists. */
    val playlistsAsList: Boolean = false,
)

/**
 * How the app asks the network for names, and what it is willing to fall back
 * to when a network can't serve the answer it wants.
 */
@Serializable
public data class NetworkSettings(
    /** Resolve names to IPv4 addresses only, for networks whose IPv6 doesn't connect. */
    val ipv4Only: Boolean = false,
)

/**
 * The level loudness normalization aims for, against YouTube's reference
 * (about −14 LUFS). [offsetDb] moves every song by the same amount; [maxGainDb]
 * caps how far a quiet song is lifted. Lifts go through a limiter, so Loud
 * doesn't clip.
 */
@Serializable
public enum class VolumeLevel(public val label: String, public val summary: String, public val offsetDb: Float, public val maxGainDb: Float) {
    QUIET("Quiet", "About 5 dB under YouTube's level, for quiet rooms and long listens", -5f, 3f),
    NORMAL("Normal", "YouTube's own reference level", 0f, 3f),
    LOUD("Loud", "About 5 dB over YouTube's level, held by a limiter so peaks don't clip", 5f, 9f),
}

/** Whose recommendations pick the songs autoplay adds. Every song still plays from YouTube Music. */
@Serializable(with = RecommenderSerializer::class)
public enum class Recommender(public val label: String, public val summary: String) {
    YOUTUBE("YouTube Music", "YouTube Music's own radio for the last song"),
    JIOSAAVN("JioSaavn", "JioSaavn's picks after the last song, strong on Indian music, found on YouTube Music"),
}

/**
 * Reads a saved choice that a later version dropped as the default, so a
 * setting left over from an earlier build doesn't reset the rest.
 */
public object RecommenderSerializer : kotlinx.serialization.KSerializer<Recommender> {
    override val descriptor: kotlinx.serialization.descriptors.SerialDescriptor =
            kotlinx.serialization.descriptors.PrimitiveSerialDescriptor(
        "Recommender", kotlinx.serialization.descriptors.PrimitiveKind.STRING,
    )
    override fun deserialize(decoder: kotlinx.serialization.encoding.Decoder): Recommender =
        runCatching { Recommender.valueOf(decoder.decodeString()) }.getOrDefault(Recommender.YOUTUBE)
    override fun serialize(encoder: kotlinx.serialization.encoding.Encoder, value: Recommender): Unit =
        encoder.encodeString(value.name)
}

/** Where lyrics can come from. */
@Serializable
public enum class LyricsSource(public val label: String, public val summary: String) {
    LRC_RED("lrc.red", "Word-by-word lyrics filed by recording, as BitChord uses them first"),
    PAXSENIX("Paxsenix", "Apple Music's word-by-word lyrics, with duets and backing vocals"),
    LRCLIB("LRCLIB", "Community lyrics, line by line and sometimes word by word"),
    LYRICSPLUS("LyricsPlus", "Word-by-word lyrics from the servers behind YouLyPlus, as Echo Music uses them"),
    BETTERLYRICS("Better Lyrics", "Word-by-word lyrics from Better Lyrics, for songs its listeners have already looked up"),
    SIMPMUSIC("SimpMusic", "Community lyrics for YouTube songs, line by line and word by word"),
    KUGOU("KuGou", "Line-synced lyrics from KuGou's large catalogue, strong on Asian music"),
    NETEASE("NetEase", "Line-synced lyrics from NetEase Cloud Music, a large catalogue of every kind of music"),
    UNISON("Unison", "Better Lyrics' community lyrics, written and timed by its users, often word by word"),
    YOUTUBE_CAPTIONS("YouTube captions", "A music video's own hand-made subtitles, timed line by line to the video"),
    YOUTUBE_MUSIC("YouTube Music", "YouTube Music's own lyrics, as plain text"),
}

/** The sourcegato id [LyricsSource] is asked under, or null when Legato supplies it itself. */
public val LyricsSource.sourcegatoId: String?
    get() = when (this) {
        LyricsSource.LRC_RED -> "lrc_red"
        LyricsSource.PAXSENIX -> "paxsenix"
        LyricsSource.LRCLIB -> "lrclib"
        LyricsSource.LYRICSPLUS -> "lyricsplus"
        LyricsSource.BETTERLYRICS -> "betterlyrics"
        LyricsSource.SIMPMUSIC -> "simpmusic"
        LyricsSource.KUGOU -> "kugou"
        LyricsSource.NETEASE -> "netease"
        LyricsSource.UNISON -> "unison"
        LyricsSource.YOUTUBE_CAPTIONS -> "youtube_captions"
        LyricsSource.YOUTUBE_MUSIC -> null
    }

/** The [LyricsSource] asked under sourcegato [id], or null when the text holds none. */
public fun lyricsSourceForId(id: String): LyricsSource? =
    LyricsSource.entries.firstOrNull { it.sourcegatoId == id }
        ?: if (id == "youtube_music") LyricsSource.YOUTUBE_MUSIC else null

@Serializable
public data class LyricsSourceEntry(val source: LyricsSource, val enabled: Boolean = true)

@Serializable
public data class LyricsSettings(
    /** Tried in this order; the first with lyrics wins unless [preferWordSynced]. */
    val sources: List<LyricsSourceEntry> = DEFAULT_LYRICS_SOURCES,
    /** Keep looking past a line-synced match for word-by-word lyrics. */
    val preferWordSynced: Boolean = true,
    /** Per-song timing shift in ms, set from the player's "Lyrics offset". */
    val offsets: Map<String, Long> = emptyMap(),
    /** A line in Latin letters under each one in another script; off by default, as most sources don't have a romanization. */
    val romanize: Boolean = false,
    /** Per-song source picked from the player's "Lyrics source"; the others aren't asked first. */
    val chosen: Map<String, LyricsSource> = emptyMap(),
    /** Lyrics text size as a share of the default (0.5 to 1.5), from the Lyrics settings slider. */
    val textScale: Float = 1f,
) {
    /**
     * The saved order, with any source added since appended at the end; lrc.red
     * and Paxsenix, the most exact of them, go in first when a saved order
     * hasn't met them yet.
     */
    val ordered: List<LyricsSourceEntry>
        get() {
            val missing = LyricsSource.entries.filter { s -> sources.none { it.source == s } }.map(::LyricsSourceEntry)
            val (front, back) = missing.partition { it.source == LyricsSource.LRC_RED || it.source == LyricsSource.PAXSENIX }
            return front + sources.distinctBy { it.source } + back
        }
}

public val DEFAULT_LYRICS_SOURCES: List<LyricsSourceEntry> = LyricsSource.entries.map(::LyricsSourceEntry)

/** Where a sharper album cover can come from. */
@Serializable
public enum class CoverSource(public val label: String, public val summary: String) {
    APPLE("Apple Music", "Official masters up to 3000 px, matched on title, artist, length and album"),
    YOUTUBE_MUSIC("YouTube Music", "The song's own cover as YouTube serves it, up to 1400 px"),
    DEEZER("Deezer", "Up to 1200 px, and the one catalogue that carries extended mixes"),
    COVER_ART_ARCHIVE("Cover Art Archive", "Community scans up to 1200 px, reached through MusicBrainz"),
}

/** The sourcegato id [CoverSource] is asked under. */
public val CoverSource.sourcegatoId: String
    get() = when (this) {
        CoverSource.APPLE -> "apple"
        CoverSource.YOUTUBE_MUSIC -> "youtube_music"
        CoverSource.DEEZER -> "deezer"
        CoverSource.COVER_ART_ARCHIVE -> "cover_art_archive"
    }

@Serializable
public data class CoverSourceEntry(val source: CoverSource, val enabled: Boolean = true)

@Serializable
public data class CoverSettings(
    /**
     * Tried in this order, and a source earlier than the art already on screen
     * may replace it. YouTube Music is a source like any other: above a
     * catalogue it keeps the song's own cover, below it lets that catalogue's
     * sharper one through.
     */
    val sources: List<CoverSourceEntry> = DEFAULT_COVER_SOURCES,
) {
    /** The saved order, with any source added since appended at the end. */
    val ordered: List<CoverSourceEntry>
        get() {
            val missing = CoverSource.entries.filter { s -> sources.none { it.source == s } }.map(::CoverSourceEntry)
            return sources.distinctBy { it.source } + missing
        }

    /** Where [source] sits in the order, whether or not it is switched on. */
    public fun positionOf(source: CoverSource): Int = ordered.indexOfFirst { it.source == source }
}

public val DEFAULT_COVER_SOURCES: List<CoverSourceEntry> = listOf(
    CoverSource.APPLE,
    CoverSource.YOUTUBE_MUSIC,
    CoverSource.DEEZER,
    CoverSource.COVER_ART_ARCHIVE,
).map(::CoverSourceEntry)

/** Where a looping motion cover for the player can come from. */
@Serializable
public enum class AnimatedCoverSource(public val label: String, public val summary: String) {
    APPLE("Apple Music", "Motion artwork the album ships with"),
    TIDAL("TIDAL", "Video covers, where the album has one"),
}

/** The sourcegato id [AnimatedCoverSource] is asked under. */
public val AnimatedCoverSource.animatedSourcegatoId: String
    get() = when (this) {
        AnimatedCoverSource.APPLE -> "apple"
        AnimatedCoverSource.TIDAL -> "tidal"
    }

@Serializable
public data class AnimatedCoverEntry(val source: AnimatedCoverSource, val enabled: Boolean = true)

@Serializable
public data class AnimatedCoverSettings(
    /** Master switch: no lookup at all while off. */
    val enabled: Boolean = true,
    /** Backdrop colours follow the playing clip frame by frame; off keeps the still cover's sampled colour. */
    val liveTint: Boolean = true,
    /** Tried in this order; the first source with a loop wins. */
    val sources: List<AnimatedCoverEntry> = DEFAULT_ANIMATED_COVER_SOURCES,
) {
    /** The saved order, with any source added since appended at the end. */
    val ordered: List<AnimatedCoverEntry>
        get() {
            val missing = AnimatedCoverSource.entries.filter { s -> sources.none { it.source == s } }.map(::AnimatedCoverEntry)
            return sources.distinctBy { it.source } + missing
        }
}

public val DEFAULT_ANIMATED_COVER_SOURCES: List<AnimatedCoverEntry> =
    AnimatedCoverSource.entries.map(::AnimatedCoverEntry)

@Serializable
public data class AddonEntry(
    /** The addon's own URL, pasted by the listener; the key of the entry. */
    val baseUrl: String,
    val enabled: Boolean = true,
    /** The listener's pick for this addon's `quality` setting, when it declares one. */
    val pickedQuality: String? = null,
    /** The manifest's name as probed when the addon was added, for listing without a network round-trip. */
    val name: String? = null,
)

@Serializable
public data class AddonSettings(
    /** User-added audio addons, in catalogue order. Empty until the listener adds one. */
    val sources: List<AddonEntry> = emptyList(),
)

/** Everything persisted, as one document: what's stored, exported and imported. */
@Serializable
public data class SettingsState(
    val sound: SoundSettings = SoundSettings(),
    val equalizer: EqualizerSettings = EqualizerSettings(),
    val playback: PlaybackSettings = PlaybackSettings(),
    val ui: InterfaceSettings = InterfaceSettings(),
    val library: LibrarySettings = LibrarySettings(),
    val lyrics: LyricsSettings = LyricsSettings(),
    val covers: CoverSettings = CoverSettings(),
    val animatedCovers: AnimatedCoverSettings = AnimatedCoverSettings(),
    val recentSearches: List<String> = emptyList(),
    val network: NetworkSettings = NetworkSettings(),
    val updates: UpdateSettings = UpdateSettings(),
    val addons: AddonSettings = AddonSettings(),
)

/** The colour the app's own scheme starts from when nothing else supplies one. */
public val SEED_COLOR: Int = 0xFF039BE5.toInt()

/**
 * App-wide settings, stored as one JSON document in SharedPreferences and
 * exposed as StateFlows so the UI and the playback service (same process)
 * both react to changes. [init] runs from the Application.
 */
public object AppSettings {
    private var prefs: SharedPreferences? = null
    private var connectivity: ConnectivityManager? = null

    // coerceInputValues: a choice a later version dropped reads back as that setting's default
    // instead of failing the whole file.
    public val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    private val _state = MutableStateFlow(SettingsState())
    public val state: StateFlow<SettingsState> = _state.asStateFlow()

    private val _sound = MutableStateFlow(SoundSettings())
    public val sound: StateFlow<SoundSettings> = _sound.asStateFlow()
    private val _equalizer = MutableStateFlow(EqualizerSettings())
    public val equalizer: StateFlow<EqualizerSettings> = _equalizer.asStateFlow()
    private val _playback = MutableStateFlow(PlaybackSettings())
    public val playback: StateFlow<PlaybackSettings> = _playback.asStateFlow()
    private val _ui = MutableStateFlow(InterfaceSettings())
    public val ui: StateFlow<InterfaceSettings> = _ui.asStateFlow()
    private val _library = MutableStateFlow(LibrarySettings())
    public val library: StateFlow<LibrarySettings> = _library.asStateFlow()
    private val _lyrics = MutableStateFlow(LyricsSettings())
    public val lyrics: StateFlow<LyricsSettings> = _lyrics.asStateFlow()
    private val _covers = MutableStateFlow(CoverSettings())
    public val covers: StateFlow<CoverSettings> = _covers.asStateFlow()
    private val _animatedCovers = MutableStateFlow(AnimatedCoverSettings())
    public val animatedCovers: StateFlow<AnimatedCoverSettings> = _animatedCovers.asStateFlow()
    private val _recentSearches = MutableStateFlow<List<String>>(emptyList())
    public val recentSearches: StateFlow<List<String>> = _recentSearches.asStateFlow()
    private val _network = MutableStateFlow(NetworkSettings())
    public val network: StateFlow<NetworkSettings> = _network.asStateFlow()
    private val _updates = MutableStateFlow(UpdateSettings())
    public val updates: StateFlow<UpdateSettings> = _updates.asStateFlow()
    private val _addons = MutableStateFlow(AddonSettings())
    public val addons: StateFlow<AddonSettings> = _addons.asStateFlow()

    /** Read by StreamResolver on every resolve: the ceiling for the network in use. */
    public val effectiveAudioQuality: AudioQuality
        get() = _playback.value.let { if (onMeteredNetwork()) it.mobileQuality else it.wifiQuality }

    /** Read by the download worker when a fetch starts: the ceiling for the network in use. */
    public val effectiveDownloadQuality: AudioQuality
        get() = _playback.value.let { if (onMeteredNetwork()) it.downloadMobileQuality else it.downloadWifiQuality }

    /** Read by the download gate: how many fetches may run at once. */
    public val effectiveParallelDownloads: Int
        get() = _playback.value.parallelDownloads.count.coerceAtLeast(1)

    /** Whether the phone has a working internet connection right now. */
    public fun isOnline(): Boolean {
        val cm = connectivity ?: return true
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    public fun onMeteredNetwork(): Boolean {
        val cm = connectivity ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    public fun init(context: Context) {
        val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
        prefs = p
        connectivity = context.getSystemService(ConnectivityManager::class.java)
        val stored = p.getString(K_STATE, null)?.let { runCatching { json.decodeFromString<SettingsState>(it) }.getOrNull() }
        publish(stored ?: migrateLegacy(p))
    }

    private fun publish(stored: SettingsState) {
        // Curves saved by the seven-band equalizer are redrawn on fifteen bands.
        val s = if (stored.equalizer.bands.size == EQ_BANDS_HZ.size) stored
        else stored.copy(equalizer = stored.equalizer.copy(bands = resampleBands(stored.equalizer.bands)))
        _state.value = s
        _sound.value = s.sound
        _equalizer.value = s.equalizer
        _playback.value = s.playback
        _ui.value = s.ui
        _library.value = s.library
        _lyrics.value = s.lyrics
        _covers.value = s.covers
        _animatedCovers.value = s.animatedCovers
        _recentSearches.value = s.recentSearches
        _network.value = s.network
        _updates.value = s.updates
        _addons.value = s.addons
        Http.ipv4Only = s.network.ipv4Only
    }

    private fun update(transform: (SettingsState) -> SettingsState) {
        val s = transform(_state.value)
        publish(s)
        prefs?.edit { putString(K_STATE, json.encodeToString(SettingsState.serializer(), s)) }
    }

    public fun updateSound(t: (SoundSettings) -> SoundSettings): Unit = update { it.copy(sound = t(it.sound)) }
    public fun updateEqualizer(t: (EqualizerSettings) -> EqualizerSettings): Unit = update { it.copy(equalizer = t(it.equalizer)) }
    public fun updatePlayback(t: (PlaybackSettings) -> PlaybackSettings): Unit = update { it.copy(playback = t(it.playback)) }
    public fun updateUi(t: (InterfaceSettings) -> InterfaceSettings): Unit = update { it.copy(ui = t(it.ui)) }

    /** Chooses the glass layer, keeping the old flags in step for saves an older version may read. */
    public fun setGlassMode(mode: GlassMode): Unit = updateUi { it.withGlassMode(mode) }
    public fun updateLibrary(t: (LibrarySettings) -> LibrarySettings): Unit = update { it.copy(library = t(it.library)) }
    public fun updateLyrics(t: (LyricsSettings) -> LyricsSettings): Unit = update { it.copy(lyrics = t(it.lyrics)) }
    public fun updateCovers(t: (CoverSettings) -> CoverSettings): Unit = update { it.copy(covers = t(it.covers)) }
    public fun updateAnimatedCovers(t: (AnimatedCoverSettings) -> AnimatedCoverSettings): Unit = update { it.copy(animatedCovers = t(it.animatedCovers)) }
    public fun updateNetwork(t: (NetworkSettings) -> NetworkSettings): Unit = update { it.copy(network = t(it.network)) }
    public fun updateUpdates(t: (UpdateSettings) -> UpdateSettings): Unit = update { it.copy(updates = t(it.updates)) }
    public fun updateAddons(t: (AddonSettings) -> AddonSettings): Unit = update { it.copy(addons = t(it.addons)) }

    /** Sets [videoId]'s lyrics offset; 0 clears it, unless [keepZero] (a 0 that overrides the automatic shift). */
    public fun setLyricsOffset(videoId: String, ms: Long, keepZero: Boolean = false): Unit = updateLyrics { l ->
        l.copy(offsets = if (ms == 0L && !keepZero) l.offsets - videoId else (l.offsets + (videoId to ms)).entries.toList().takeLast(500).associate { it.toPair() })
    }

    /** Pins [videoId]'s lyrics to [source]; null goes back to the usual order. */
    public fun setLyricsSource(videoId: String, source: LyricsSource?): Unit = updateLyrics { l ->
        l.copy(chosen = if (source == null) l.chosen - videoId else (l.chosen - videoId + (videoId to source)).entries.toList().takeLast(500).associate { it.toPair() })
    }

    public fun setAutoplay(enabled: Boolean): Unit = updatePlayback { it.copy(autoplay = enabled) }

    public fun addRecentSearch(query: String): Unit = update { s ->
        s.copy(recentSearches = (listOf(query) + s.recentSearches.filterNot { it.equals(query, true) }).take(MAX_RECENT))
    }

    public fun removeRecentSearch(query: String): Unit = update { it.copy(recentSearches = it.recentSearches - query) }

    public fun clearRecentSearches(): Unit = update { it.copy(recentSearches = emptyList()) }

    public fun exportJson(): JsonElement = json.encodeToJsonElement(SettingsState.serializer(), _state.value)

    public fun importJson(element: JsonElement) {
        val s = json.decodeFromJsonElement(SettingsState.serializer(), element)
        update { s }
    }

    /** Settings saved by the previous version, one key per value. */
    private fun migrateLegacy(p: SharedPreferences): SettingsState {
        fun <E : Enum<E>> enumOf(values: Array<E>, name: String?, default: E): E =
            values.firstOrNull { it.name == name } ?: default
        if (!p.contains("theme_mode")) return SettingsState()
        return SettingsState(
            sound = SoundSettings(
                speed = p.getFloat("sound_speed", 1f),
                pitch = p.getFloat("sound_pitch", 1f),
                reverb = enumOf(ReverbLevel.entries.toTypedArray(), p.getString("sound_reverb", null), ReverbLevel.OFF),
                bassBoost = p.getInt("sound_bass", 0),
            ),
            playback = PlaybackSettings(autoplay = p.getBoolean("autoplay", true)),
            recentSearches = p.getString("recent_searches", null)?.split('\u001F')?.filter { it.isNotBlank() }.orEmpty(),
        )
    }

    private const val MAX_RECENT = 12
    private const val K_STATE = "state_v2"
}


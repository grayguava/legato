package com.grayguava.legato.ui.moods

import com.grayguava.legato.base.model.MoodGenre
import com.grayguava.legato.base.model.MoodGenreSection

/** A server mood that the app shows, with the artwork drawn for it. */
internal data class Mood(val genre: MoodGenre, val art: MoodArt)

private data class MoodEntry(val title: String, val art: MoodArt)

/**
 * The moods Home shows, in the order it shows them, and the shape each one
 * draws. Curated rather than sliced off the server's list: YouTube's is
 * alphabetical, so a first-six cut would be chill, commute, energize, feel
 * good, focus, gaming. Left out on purpose: seasonal ones such as hanukkah,
 * which would appear and vanish on their own.
 */
private val CATALOG = listOf(
    MoodEntry("chill", MoodArt.STONES),
    MoodEntry("energize", MoodArt.BOLT),
    MoodEntry("feel good", MoodArt.STAR),
    MoodEntry("focus", MoodArt.RINGS),
    MoodEntry("sleep", MoodArt.EYE),
    MoodEntry("romance", MoodArt.HEART),
    MoodEntry("party", MoodArt.CONFETTI),
    MoodEntry("workout", MoodArt.PULSE),
    MoodEntry("sad", MoodArt.SPIRAL),
    MoodEntry("commute", MoodArt.ROAD),
    MoodEntry("gaming", MoodArt.SQUARES),
)

/** How many of [orderedMoods] Home's row shows; the rest wait behind Show all. */
internal const val MOOD_ROW_SIZE = 6

/**
 * The server's moods, kept to the catalogue and put in its order. A mood
 * missing from the server is simply absent, so the row never has a gap; a
 * server mood outside the catalogue (genres too) never appears.
 */
internal fun orderedMoods(sections: List<MoodGenreSection>): List<Mood> {
    val found = sections.asSequence().flatMap { it.items }.associateBy { it.title.trim().lowercase() }
    return CATALOG.mapNotNull { entry -> found[entry.title]?.let { Mood(it, entry.art) } }
}

/** The server's genre buttons, flattened into one row, in the server's order. */
internal fun genres(sections: List<MoodGenreSection>): List<MoodGenre> =
    sections.filter { it.title.contains("genre", ignoreCase = true) }
        .flatMap { it.items }
        .distinctBy { it.browseId + it.params.orEmpty() }

/** The art that belongs to a mood page, matched like the row matches the server. */
internal fun moodArt(title: String): MoodArt? =
    CATALOG.firstOrNull { it.title == title.trim().lowercase() }?.art

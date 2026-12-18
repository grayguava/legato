package com.grayguava.legato.ui.moods

import com.grayguava.sourcegato.api.browse.MoodGenre
import com.grayguava.sourcegato.api.browse.MoodGenreSection
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodCatalogTest {
    private fun moods(vararg titles: String) =
        MoodGenreSection("youtube", "Moods", titles.map { MoodGenre("youtube", it, "FEmusic_moods_and_genres_category", it.lowercase()) })

    @Test fun keepsTheCatalogueOrderNotTheServerOrder() {
        val sections = listOf(moods("Workout", "Sleep", "Chill", "Romance", "Focus", "Feel good", "Energize"))
        assertEquals(
            listOf("Chill", "Energize", "Feel good", "Focus", "Sleep", "Romance", "Workout"),
            orderedMoods(sections).map { it.genre.title },
        )
    }

    @Test fun dropsGenresAndSeasonalMoods() {
        val sections = listOf(moods("Hanukkah", "Chill", "Pop"))
        assertEquals(listOf("Chill"), orderedMoods(sections).map { it.genre.title })
    }

    @Test fun matchesTitlesIgnoringCaseAndSpace() {
        val sections = listOf(moods(" CHILL ", "Feel Good"))
        assertEquals(listOf("chill", "feel good"), orderedMoods(sections).map { it.genre.title.trim().lowercase() })
    }

    @Test fun missingMoodsLeaveNoGap() {
        val sections = listOf(moods("Chill", "Sleep"))
        assertEquals(listOf("Chill", "Sleep"), orderedMoods(sections).map { it.genre.title })
    }

    @Test fun genresComeInCatalogueOrderNotServerOrder() {
        val sections = listOf(
            MoodGenreSection("youtube", "Genres", listOf("Jazz", "Pop", "Rock").map { MoodGenre("youtube", it, "FEmusic_moods_and_genres_category", it.lowercase()) }),
        )
        assertEquals(listOf("Pop", "Rock", "Jazz"), orderedGenres(sections).map { it.title })
    }

    @Test fun genresLeaveOutLanguagesRegionsErasAndMoods() {
        val buttons = listOf("Hindi", "African", "Arabic", "Decades", "Monsoon", "Family", "Pop", "Jazz")
            .map { MoodGenre("youtube", it, "FEmusic_moods_and_genres_category", it.lowercase()) }
        val sections = listOf(
            MoodGenreSection("youtube", "Genres", buttons),
            // A mood grid does not supply genres, even when a title matches.
            MoodGenreSection("youtube", "Moods", listOf(MoodGenre("youtube", "Romance", "FEmusic_moods_and_genres_category", "romance"))),
        )
        assertEquals(listOf("Pop", "Jazz"), orderedGenres(sections).map { it.title })
    }

    @Test fun missingGenresLeaveNoGap() {
        val sections = listOf(
            MoodGenreSection("youtube", "Genres", listOf(MoodGenre("youtube", "Metal", "FEmusic_moods_and_genres_category", "metal"))),
        )
        assertEquals(listOf("Metal"), orderedGenres(sections).map { it.title })
    }
}

package com.grayguava.legato.ui.moods

import com.grayguava.legato.base.model.MoodGenre
import com.grayguava.legato.base.model.MoodGenreSection
import org.junit.Assert.assertEquals
import org.junit.Test

class MoodCatalogTest {
    private fun moods(vararg titles: String) =
        MoodGenreSection("Moods", titles.map { MoodGenre(it, "FEmusic_moods_and_genres_category", it.lowercase()) })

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
            MoodGenreSection("Genres", listOf("Jazz", "Pop", "Rock").map { MoodGenre(it, "FEmusic_moods_and_genres_category", it.lowercase()) }),
        )
        assertEquals(listOf("Pop", "Rock", "Jazz"), orderedGenres(sections).map { it.title })
    }

    @Test fun genresLeaveOutLanguagesRegionsErasAndMoods() {
        val buttons = listOf("Hindi", "African", "Arabic", "Decades", "Monsoon", "Family", "Pop", "Jazz")
            .map { MoodGenre(it, "FEmusic_moods_and_genres_category", it.lowercase()) }
        val sections = listOf(
            MoodGenreSection("Genres", buttons),
            // A mood grid does not supply genres, even when a title matches.
            MoodGenreSection("Moods", listOf(MoodGenre("Romance", "FEmusic_moods_and_genres_category", "romance"))),
        )
        assertEquals(listOf("Pop", "Jazz"), orderedGenres(sections).map { it.title })
    }

    @Test fun missingGenresLeaveNoGap() {
        val sections = listOf(
            MoodGenreSection("Genres", listOf(MoodGenre("Metal", "FEmusic_moods_and_genres_category", "metal"))),
        )
        assertEquals(listOf("Metal"), orderedGenres(sections).map { it.title })
    }
}

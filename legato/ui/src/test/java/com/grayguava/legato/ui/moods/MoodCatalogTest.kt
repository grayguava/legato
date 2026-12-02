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
}

package com.grayguava.legato.base.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {
    private val body = """
        ## What's new

        ### Highlights

        <!-- two or three lines a person would actually repeat -->

        - **Find your mood** is on Home: eleven moods, each drawn as its own card.
        - Popup headers close with a hairline.

        ### Fixes

        - Opening a playlist's search puts the keyboard up at once.

        ### Security

        - nothing

        ### Docs

        - Badge row changed.

        ### Internal

        The following dependencies have been updated:

        - Ktor 3.5.2 → 3.6.2.

        **Commit**:
        ```
        abc123
        ```

        **Full Changelog**: https://example.test/compare/a...b
    """.trimIndent()

    @Test
    fun `sections keep their order and their bullets`() {
        val sections = parseReleaseNotes(body)

        assertEquals(listOf("Highlights", "Fixes"), sections.map { it.title })
        assertEquals(2, sections.first().items.size)
        assertTrue(sections.first().items.first().contains("**Find your mood**"))
    }

    @Test
    fun `the repository's furniture is left out`() {
        val sections = parseReleaseNotes(body)
        val text = sections.flatMap { it.items }.joinToString(" ")

        assertTrue(sections.none { it.title == "Internal" })
        assertTrue(sections.none { it.title == "Docs" })
        assertTrue(!text.contains("Badge row"))
        assertTrue(!text.contains("Ktor"))
        assertTrue(!text.contains("abc123"))
        assertTrue(!text.contains("Full Changelog"))
        assertTrue(!text.contains("two or three lines"))
    }

    @Test
    fun `a section that says nothing is dropped`() {
        assertTrue(parseReleaseNotes(body).none { it.title == "Security" })
    }

    @Test
    fun `a body with no notes gives no sections`() {
        assertTrue(parseReleaseNotes("").isEmpty())
        assertTrue(parseReleaseNotes("### Internal\n\n- something").isEmpty())
    }

    @Test
    fun `a release's body is kept from the answer`() {
        val answer = """
            {"tag_name":"v1.2.3","body":"### Fixes\n\n- One thing.","assets":[]}
        """.trimIndent()

        assertEquals("### Fixes\n\n- One thing.", parseRelease(answer)?.body)
    }
}

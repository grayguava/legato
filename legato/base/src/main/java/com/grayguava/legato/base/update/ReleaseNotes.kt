package com.grayguava.legato.base.update

/** One heading of a release's notes and the lines under it. */
public data class NotesSection(val title: String, val items: List<String>)

/** Headings a phone has no use for: machinery, docs and security notices are for the repository. */
private val HIDDEN_SECTIONS = setOf("internal", "docs", "security")

/** The release page's own heading, which says nothing a phone needs above the sections. */
private val HIDDEN_TITLES = setOf("what's new", "whats new")

/**
 * A release body, read as the sections a phone shows: headings and their
 * bullets, with the repository's furniture left out — HTML comments, the
 * Internal, Docs and Security sections, the commit and the changelog link. A section whose only
 * line is "nothing" has nothing to say and goes too.
 *
 * The text keeps its `**` markers, so the caller can set those runs in bold.
 */
public fun parseReleaseNotes(markdown: String): List<NotesSection> {
    val sections = mutableListOf<NotesSection>()
    var title: String? = null
    var items = mutableListOf<String>()
    var hidden = false
    var inFence = false
    var inComment = false

    fun flush() {
        val kept = items.filterNot { it.isBlank() || it.equals("nothing", ignoreCase = true) }
        if (title != null && kept.isNotEmpty()) sections += NotesSection(title!!, kept)
        items = mutableListOf()
    }

    for (raw in markdown.lineSequence()) {
        val line = raw.trim()
        if (inFence) {
            if (line.startsWith("```")) inFence = false
            continue
        }
        if (inComment) {
            if (line.contains("-->")) inComment = false
            continue
        }
        when {
            line.startsWith("<!--") -> if (!line.contains("-->")) inComment = true
            line.startsWith("```") -> inFence = true
            line.startsWith("## ") || line.startsWith("### ") -> {
                flush()
                val name = line.removePrefix("###").removePrefix("##").trim()
                hidden = name.lowercase() in HIDDEN_SECTIONS
                title = if (hidden || name.lowercase() in HIDDEN_TITLES) null else name
            }
            hidden -> Unit
            line.startsWith("- ") -> items += line.removePrefix("- ").trim()
            // The commit and changelog lines close the release page; neither is a note.
            line.startsWith("**Commit**") || line.startsWith("**Full Changelog**") -> Unit
            line.isNotEmpty() && title != null -> items += line
        }
    }
    flush()
    return sections
}

## What's new

### Highlights

- **Song info, tidier**: the details are centred now, and the sheet no longer asks for a retry just because Apple Music or MusicBrainz are rate-limiting.
- **Pasted links just work**: paste an Apple Music, Deezer, YouTube or other shared song link into search and it resolves to that song — YouTube links by video id, the rest by title and artist.
- **Playlist pages get a proper header**: the cover runs full-width from the very top of the screen at 47% of its height, fading into the page tint with the title, subtitle and track count centred at its foot. Pulling down from the top leaves the cover where it is instead of dragging it along, the buttons row sits at 90% width with equal space above and below it, and song rows run at 95% width.
- **Artist pages match**: the photo runs from the very top at 47% of the screen under the same tint fade, with the name and audience counts centred past its foot, the buttons row at 90% width, and the page colour derived from the photo the same way a playlist page derives its from the cover.
- **Detail top bars, lighter**: scrolling on playlist, album, artist and mood pages now shows just a soft top fade and the floating glass buttons — no title slides in and no blur strip frosts over the list, so these pages scroll smoother with Liquid Glass on.
- **Dock and glass, polished**: the dock is now a centred capsule in obsidian frost with a centred button group, wider tab slots, drag to switch tabs and a minimized state that lands on the band edges as before.
- **Library, one less page**: every playlist appears directly on the Library page; the separate All playlists page is gone.
- **One font**: a single bundled Inter family in the Mochy default treatment replaces the mix of Inter Display and alternates.

### Fixes

- Song info no longer asks for a retry over catalogue rate limits: the sheet and the cover lookups now share one polite timer for Apple Music and MusicBrainz, so they can't knock too fast together.

### Security

- nothing

### Improvements

- The song-info sheet's details are centred now.
- What's-new notes in the app no longer show the Docs and Security sections.
- The search page uses the settings-style search bar instead of the glass one.
- Cover corners are a uniform 5dp everywhere: home shelves, mood shelves, playlist headers, Library cards and list thumbnails, and Replay rows.
- The dock frost is more transparent, its orb only highlights while open, and the expanded pill is wider for two tabs.
- Playlist and album headings state the kind once: Album · Artist · Year on one line, tracks and duration on the next, with no repeated words.
- Cover fades follow a calculated smooth progression into the page tint, and the tint itself is derived from the artwork the way the player derives its colours, so a square cover's own lettering stays visible through the fade.
- Artist page sections are evenly spaced, with the same separator under Top songs as under every shelf below it.
- The YouTube Music sign-in page is bare now: the usual top row, then Google's own page edge to edge underneath it, with none of Legato's framing around it.
- Updates gained a Get the apk directly row under Download, opening the release file in your browser when the built-in installer fails.
- About gained a Join Discord row under Star on GitHub, and Export diagnostics is now App diagnostics: Export shares the log from the last 1, 3, 6 or 12 hours, and Manage shows how much log is kept, with a Clear log option beside Cancel.
- Network is its own settings page now, built like Updates: the connection facts up top (type, DNS, VPN enabled), then routing and a service check that reaches every host the app talks to — audio, song info and links, lyrics, covers, updates and the rest — with results in a compact centred table that Hide results clears.
- The explicit E scales with the title it trails, from a small mark in song rows to a proper badge beside big playlist headings.
- The player's volume bar is shown by default again.
- Playlist top actions are separate glass circles now, in share, sort, menu order, and Share has left the menu.
- In-list playlist search uses the same field as Search and Settings, slightly translucent so the page colour shows through, with equal space above and below it; all search fields are a proper 56dp tall so their text is no longer clipped.
- Mood and genre headers clear the floating back button by a proper margin, and the explicit E trails song, album and player titles instead of sitting beside the artist name.

### Docs

- The README badge row is four outline badges from shieldcn: Android 8.0+, the latest release, the download count and Discord, replacing the old shields.io endpoint badge.
- The README features are listed in grouped columns: Playback, Downloads & cache, Library & account, Lyrics, Audio and Interface.
- The architecture and release guides are current again: the download module, the sourcegato layout and the present release workflow, including how the notes sections, the Discord announcement and the signing secrets actually work.

### Internal

- Lyrics, song info, artwork, shared song links and the YouTube platform itself now come from sourcegato 0.12.0, one master version for its lyrics, songinfo, artwork, youtube, links, api and net modules. Legato's own lyrics module, Apple/MusicBrainz song-info providers, cover catalogues, Innertube client, response parser and stream resolvers are gone; screens consume sourcegato browse types directly and the repository adapts `Track` to `Song` at its boundary.
- The in-app release-notes parser hides Internal, Docs and Security sections; they remain here on the release page.
- The updater accepts both the versioned release asset names and the constant bare `<arch>.apk` names while asset naming transitions; the versioned matching is marked for removal once bare names have shipped for a few releases.
- Dead files, symbols and workflows left behind by the migrations removed, including the badge-count and download-link workflows the README no longer needs.
- Releases announce on Discord when published, through the existing Discord workflow triggered by the release event.
- Glass values live in one token set (`LiquidGlass` / `Glass.tokensFor(mode)`): dock, menus (now `MenuPanel.kt`), buttons, panels and frost all resolve from it.
- The playlist/album heading is one shared component placed at the very top of its page with no status-bar inset, its artwork under a calculated tint-overlay fade; all five playlist pages use it, and the artist hero shares the same fade brush.
- Liquid Glass detail pages capture the scrolling page once instead of recording it for two systems, and haze surfaces sample at a radius-based downscale, which is where their scroll smoothness now comes from.

**Commit**:
```
<commit>
```

**Full Changelog**: https://github.com/grayguava/legato/compare/<previous>...<tag>

## What's new

### Highlights

- Downloads: keep a song — or a whole playlist — on this phone and play it with no connection, at a quality set per network. A playlist's download button pauses and resumes the lot, and how many songs fetch at once is yours to set (0, 2, 4, 6 or 8).
- Library, quieter: the title sits lower under the account button with hairlines around plain icon rows for Replay, On this phone, Cached songs and Downloaded songs; playlists follow in cards or rows, switched by a Grid/List control right there on the page.
- Import a playlist by link: paste a YouTube Music playlist link in New playlist and a copy lands in your library, songs in order, opened for you.
- Liquid Glass, retuned to the lighter material: a soft 8dp frost, gentler colour lift and a shallow lens under a flat tint — with a performance mode and a reduce-blur switch in Appearance for phones that feel it.
- Artist pages now match playlists: the name sits in the photo's fade, subscribers and monthly audience read on one line with their icons, and Play and Shuffle are the same glass, one colour from rest through scrolling.

### Features

- Cached songs keep their words: a song the cache is holding still shows its lyrics with no connection. **Settings > Storage** has a switch for it, and clearing the song cache clears them too.
- Downloads: keep a song on this phone from any song menu, or a whole playlist or album from its page, playable with no connection. Kept songs are marked wherever they appear, a playlist's download button fills as it goes and pauses/resumes the downloads, and **Settings > Audio quality** sets the quality per network (so one started on mobile data is smaller rather than refused) and how many songs fetch together.
- The song cache now holds 1 GB by default, so more of what you hear stays playable offline.
- Settings search is an inline box under the title now — tap it, type, and matches from every page show where each setting lives.

### Fixes

- A slider drag holds the page still. A slightly diagonal finger no longer scrolls the settings out from under the knob.
- The artist page's Play and Shuffle no longer carry a second, darker band across the top; the glass is one colour at rest and while scrolling.
- Lyrics found while a song is still being cached are kept, instead of vanishing when the cache entry lands.
- The player's menu now has Add to playlist, opening the same picker as every other song menu.
- Updating in the app works on Android 12 and older again: the install confirmation read an API 33-only call and crashed the app on sight.
- Back buttons are chevron.left in a glass circle everywhere — one rim, no oval — and the account button on Home no longer stacks a second ring inside its glass.
- Song info no longer asks for a retry over catalogue rate limits: the sheet and the cover lookups now share one polite timer for Apple Music and MusicBrainz, so they can't knock too fast together.

### Security

<!-- one line per change, or "nothing" if there is none -->

### Improvements

- Artist shelves sit in the same dress as Home's — same heading size, card corners, gap and shelf line — so the pages read as one design.
- Playlist buttons wear SF symbols (shuffle, share, download, search, play), and search's source row is the app-wide segmented pill; the segmented controls themselves are a touch shorter now.
- Playlists are added from a song's own menu only — the in-playlist browsing used to add them is gone — and a playlist that lives only on this phone has no share entry until it's on YouTube Music.
- Empty playlist pages are one plain line now, like search's hint: what to do next, nothing around it.
- On this phone, Cached songs and Downloaded songs open like ordinary playlists, their covers collaged from their songs' artwork; managing downloads moved out of Settings, since Library already has the page.
- The account button is smaller, one grey gear at its centre on Home and Library alike, and no longer carries an update dot.
- The bottom dock is icons only now — Home and Library without their captions.
- The artist page's name and counts are centred under the photo, and the buttons bend the page's still layer rather than the scrolling content.
- About is three rows: Star on GitHub with the mark, Updates, and Export diagnostics. Nothing else on the page.
- The song-info sheet's details are centred now.

### Docs

- The README badge row is four outline badges from shieldcn — Android 8.0+, the latest release, the download count and Discord — replacing the old shields.io endpoint badge.
- The wiki now covers the Library redesign, the glass retune and toggles, and downloads.

### Internal

- Lyrics, song info, artwork and the YouTube platform itself now come from sourcegato 0.7.0, one master version for its lyrics, songinfo, artwork, youtube, api and net modules. Legato's own lyrics module, Apple/MusicBrainz song-info providers, cover catalogues, Innertube client and stream resolvers are gone, replaced by thin delegating facades. The response parser is the last piece still in Legato; the repository layer moves to sourcegato's browse types next.

**Commit**:
```
<commit>
```

**Full Changelog**: https://github.com/grayguava/legato/compare/<previous>...<tag>

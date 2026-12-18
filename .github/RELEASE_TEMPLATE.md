## What's new

### Highlights

- Song info, tidier: the details are centred now, and the sheet no longer asks for a retry just because Apple Music or MusicBrainz are rate-limiting.

### Fixes

- Song info no longer asks for a retry over catalogue rate limits: the sheet and the cover lookups now share one polite timer for Apple Music and MusicBrainz, so they can't knock too fast together.

### Security

<!-- one line per change, or "nothing" if there is none -->

### Improvements

- The song-info sheet's details are centred now.

### Docs

- The README badge row is four outline badges from shieldcn: Android 8.0+, the latest release, the download count and Discord, replacing the old shields.io endpoint badge.
- The architecture and release guides are current again: the download module, the sourcegato layout and the present release workflow.

### Internal

- Lyrics, song info, artwork and the YouTube platform itself now come from sourcegato 0.9.1, one master version for its lyrics, songinfo, artwork, youtube, api and net modules. Legato's own lyrics module, Apple/MusicBrainz song-info providers, cover catalogues, Innertube client, response parser and stream resolvers are gone, replaced by thin delegating facades; the repository reads through sourcegato's browse surface and adapts its types at the boundary.
- The updater accepts both the versioned release asset names and the constant bare `<arch>.apk` names while asset naming transitions; the versioned matching is marked for removal once bare names have shipped for a few releases.
- Dead files and symbols left behind by the migrations removed, including the badge-count and download-link workflows the README no longer needs.

**Commit**:
```
<commit>
```

**Full Changelog**: https://github.com/grayguava/legato/compare/<previous>...<tag>

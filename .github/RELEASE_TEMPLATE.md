## What's new

### Highlights

- **Song info, tidier**: the details are centred now, and the sheet no longer asks for a retry just because Apple Music or MusicBrainz are rate-limiting.

### Fixes

- Song info no longer asks for a retry over catalogue rate limits: the sheet and the cover lookups now share one polite timer for Apple Music and MusicBrainz, so they can't knock too fast together.

### Security

- nothing

### Improvements

- The song-info sheet's details are centred now.

### Docs

- The README badge row is four outline badges from shieldcn: Android 8.0+, the latest release, the download count and Discord, replacing the old shields.io endpoint badge.
- The README features are listed in grouped columns: Playback, Downloads & cache, Library & account, Lyrics, Audio and Interface.
- The architecture and release guides are current again: the download module, the sourcegato layout and the present release workflow.

### Internal

- Lyrics, song info, artwork, shared song links and the YouTube platform itself now come from sourcegato 0.11.0, one master version for its lyrics, songinfo, artwork, youtube, links, api and net modules. Legato's own lyrics module, Apple/MusicBrainz song-info providers, cover catalogues, Innertube client, response parser and stream resolvers are gone; screens consume sourcegato browse types directly and the repository adapts `Track` to `Song` at its boundary.
- The updater accepts both the versioned release asset names and the constant bare `<arch>.apk` names while asset naming transitions; the versioned matching is marked for removal once bare names have shipped for a few releases.
- Dead files, symbols and workflows left behind by the migrations removed, including the badge-count and download-link workflows the README no longer needs.
- Releases announce on Discord when published, through the existing Discord workflow triggered by the release event.

**Commit**:
```
<commit>
```

**Full Changelog**: https://github.com/grayguava/legato/compare/<previous>...<tag>

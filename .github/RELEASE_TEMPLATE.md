## What's new

### Highlights

- **Song info, tidier**: the details are centred now, and the sheet no longer asks for a retry just because Apple Music or MusicBrainz are rate-limiting.

### Fixes

- Song info no longer asks for a retry over catalogue rate limits: the sheet and the cover lookups now share one polite timer for Apple Music and MusicBrainz, so they can't knock too fast together.

### Improvements

- The song-info sheet's details are centred now.

**Commit**:
```
<commit>
```

**Full Changelog**: https://github.com/grayguava/legato/compare/<previous>...<tag>

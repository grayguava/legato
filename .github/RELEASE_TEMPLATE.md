## What's new

### Highlights

- You can add your own audio sources as add-ons: paste an addon server URL in Settings → Accounts and services → Add-ons, and when a song matches what an addon holds, playback and downloads can use its stream instead of YouTube's. It upgrades to lossless only when the actual stream proves to be the recording it claims to be.

### Fixes

- Fixed a crash on startup in release builds, where the database constructor created reflectively at launch could be stripped away.
- If an addon stream refuses during playback, the song now falls back to YouTube's stream at the same spot instead of erroring.
- Fixed the Animated covers switch not applying in-session: the settings flow behind it was never published, so the toggle (and the new Drifting colours switch) looked stuck.

### Security

- nothing

### Improvements

- The Add-ons page lists addons in the order they are tried: drag a row by its handle to reorder, switch one off, or pick its declared quality right on the row. Tapping a row shows its URL, version and a colour-coded status (Not tested, Reachable, or the error), with a Test connection row above Cancel and Remove addon.
- Adding an addon probes first: paste a URL in the Add addon popup and Save keeps it only when the server answers healthy, with short errors like "Error: HTTP 401" instead of walls of URL.
- Addon hosts join Network's service check, so a dead addon shows up next to every other service the app talks to.
- Quality is now Low, Normal, High and Lossless: Lossless is the default everywhere and is the only rung that asks addons for a bit-exact stream, falling back to the best YouTube audio when none verifies.
- Glass style is now Static or Liquid Glass: Static surfaces are fully static with no blur anywhere, and all frost and lens effects live in Liquid Glass.
- Static mode's floating chrome (the dock, side rail, search orb, menus and mini player) now shares one monochrome look: a single fully opaque dark-gray fill with light grayish-white borders, instead of translucent obsidian pieces at mismatched shades.
- The frosted edge now covers the top and bottom edges (the setting is renamed "Frosted top and bottom edges") and runs 20% stronger, with a longer reach, denser fade and wider blur where Liquid Glass blurs.
- The settings gear on Home and Library is larger than before.
- Animated covers in the player: when Apple Music, TIDAL or the community canvas index has motion artwork for the song, the cover loops it over the still art. Still and loop alike run from the top of the screen. Switch it (marked Beta) on the Player settings page, and its sources under Settings → Cover sources. The backdrop colours follow the clip live as it plays, unless the Beta Drifting colours switch under it is off, which keeps the still cover's colours.
- Lyrics text is larger by default, with a size slider under Settings → Player and lyrics → Lyrics (50% to 150%).
- Stats for nerds now shows bitrate, container and bit depth, and names the extractor that served the song, with its provider and start time on a second line.
- Artist pages play Apple's wide looping header clip when the artist has one, on any network, centre-cropped to fill the header and tinted live from the clip itself.
- Songs start on YouTube immediately. A verified addon stream found in the background swaps in mid-song instead of delaying the start.
- New playlist import now also takes public Spotify and Apple Music playlist links: pick the source in the dialog, tracks are matched on YouTube Music, and the source playlist's cover is downloaded and kept with the copy until the playlist is deleted. Long Apple Music playlists may only include their first songs, which the import summary says when it happens. Repeating an import reuses already-matched songs instead of searching them again.
- Segmented choices fit their container instead of truncating their labels in narrow popups.
- Page and player colours now seed from the artwork's majority hue, deterministically and lightened a touch, so the same cover no longer flips its tint between visits.
- Switching between the cover, the lyrics and the queue now crossfades smoothly (swipes scrub the fade) instead of the cover flying between sizes.
- Unsynced lyrics no longer draw a translucent card behind every line unless you are picking lines to share, the lyrics backdrop is darker, and the Back to the music button is now a glass pill that slides in.
- The Add-ons rows and the IPv4-only row have a new icon.

### Docs

- The architecture and release guides were updated for the add-on service module, the bare release asset names and the current ProGuard keeps.

### Internal

- The build toolchain moved to Gradle 9.9.4, AGP 9.5.3 and Kotlin 2.5.0, with AGP 9's transitional opt-outs in `gradle.properties`.
- Legato pins sourcegato at 0.16.0 across every artifact, including the `addons` module, the playlist-import reading in `:links` (Spotify and Apple Music, no sign-in) behind playlist import, and animated-cover reading in `:artwork` behind the player's motion artwork; the settings pin aligns to the same master version.
- Release assets are now just `arm64-v8a.apk` and `universal.apk` under constant bare names. We dropped the armeabi-v7a and x86_64 builds, and the updater's legacy versioned-name matching stays until bare names have shipped a few releases.
- Addon handling lives in its own `:addonService` module (catalogue lifecycle, candidate matching and stream verification behind one facade), so a future first-party addon and its hardware-proof lockdown land there without touching playback or sourcing.
- `FloatingDialog` gained a `stackedButton` slot: a full-width flat action row between the text and the side-by-side buttons, at exactly the same height as the buttons below it.
- The repository carries a `FUNDING.yml` for GitHub Sponsors.

**Commit**:
```
<commit>
```

**Full Changelog**: https://github.com/grayguava/legato/compare/<previous>...<tag>

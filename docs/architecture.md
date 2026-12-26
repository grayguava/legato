# Architecture

Eleven Gradle modules under `legato/`. Dependencies point one way, downward: a
module never depends on something above it.

| Module | Holds | Depends on |
| --- | --- | --- |
| `app` | The shell: manifest, activity, Application, home-screen widget. | `base`, `settings`, `source`, `library`, `audio`, `download`, `ui` |
| `ui` | Every screen, the settings pages, navigation, the updater's UI. | `uicore`, `player`, `base`, `settings`, `source`, `library`, `audio`, `download`, `addonService` |
| `player` | The player's panes, queue, lyrics view and gestures. | `uicore`, `base`, `settings`, `source`, `library`, `audio` |
| `audio` | The playback service, audio effects, the song cache, the resolved stream's output. | `base`, `settings`, `source`, `library`, `download` |
| `uicore` | The design system: glass and its materials, icons, shared components. | `base`, `settings`, `source`, `library`, `audio`, `download` |
| `library` | Local music, playlists, accounts, listening history. | `base`, `settings`, `source` |
| `download` | Songs kept on this phone: download records, fetch workers, pause and resume. | `base`, `settings`, `source` |
| `addonService` | User-added audio add-ons: catalogue lifecycle, candidate matching, stream verification and the future hardware-proof lockdown. | `base`, `settings`, `source` |
| `source` | The YouTube Music catalogue and Innertube, stream resolution, local scan, links and metadata, and Legato's wiring of the sourcegato song-info and cover services. | `base`, `settings` |
| `settings` | The settings model, its defaults and how it is saved. | `base` |
| `base` | What everything else uses: logging, HTTP, update parsing. | — |

`app` is a shell and nothing else; everything a listener sees is in `ui`. If a
screen needs data, the module that owns that data is below it.

## Where a change goes

- A new or changed screen → `ui`, with its pieces in `uicore` if another screen
  can use them.
- A new setting → the model and default in `settings`, the row in
  `ui/settings/SettingsScreen.kt`, and its category in `SettingsLayout.kt`.
  `SettingsDefaultsTest` fails when a default moves without being stated.
- Playback, effects, caching or the service → `audio`.
- Downloads: records, fetching, pause and resume → `download`.
- A catalogue call or stream resolver → `source`. Cover, song-info and animated-cover lookups are sourcegato's; their Legato wiring (settings order, cache files, the local-art guard) is in `source` too.
- Lyrics fetching or timing → sourcegato's `lyrics`; the pieces that need Legato's Innertube layer (captions, YouTube Music's own text) live in `player`'s LyricsSources.kt.
- Local files, playlists, accounts or history → `library`.
- The updater: release parsing in `base/update`, the download and install in
  `ui/update`.
- Logging, HTTP or a shared extension → `base`. Nothing in `base` may depend on
  a module above it.

## The rules that surprise people

- Nothing is renamed or optimized in a release build, only shrunk. Stream
  resolution reaches NewPipe, Rhino and Ktor by reflection, so the ProGuard rules
  are in `legato/app/proguard-rules.pro` on purpose.
- Glass is a mode, not a flag: Static (the settings label for the internal `MATERIAL` mode; fully static fills, no blur anywhere)
  or Liquid Glass (the only mode that blurs). `GlassMode` in `settings` drives
  one material set in `uicore` (`LiquidGlass` / `Glass.tokensFor(mode)` in
  `GlassMaterial.kt` — dock, menus, buttons, panels and frost all resolve from
  it); the player keeps its artwork colours in every mode.
- The local profile photo is copied into app storage. The picked URI's grant can
  be withdrawn, and the photo would go blank with it.

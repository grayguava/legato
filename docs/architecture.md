# Architecture

Ten Gradle modules under `legato/`. Dependencies point one way, downward: a
module never depends on something above it.

| Module | Holds | Depends on |
| --- | --- | --- |
| `app` | The shell: manifest, activity, Application, home-screen widget. | `base`, `settings`, `source`, `library`, `audio`, `ui` |
| `ui` | Every screen, the settings pages, navigation, the updater's UI. | `uicore`, `player`, `base`, `settings`, `source`, `lyrics`, `library`, `audio` |
| `player` | The player's panes, queue, lyrics view and gestures. | `uicore`, `base`, `settings`, `source`, `lyrics`, `library`, `audio` |
| `audio` | The playback service, audio effects, the song cache, the resolved stream's output. | `base`, `settings`, `source`, `library` |
| `uicore` | The design system: glass and its materials, icons, shared components. | `base`, `settings`, `source`, `library`, `audio` |
| `library` | Local music, playlists, accounts, listening history. | `base`, `settings`, `source` |
| `lyrics` | Fetching, syncing and romanizing lyrics. | `base`, `settings`, `source` |
| `source` | The YouTube Music catalogue, its requests and the cover sources. | `base`, `settings` |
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
- A catalogue call, a cover source or a stream resolver → `source`.
- Lyrics fetching or timing → `lyrics`.
- Local files, playlists, accounts or history → `library`.
- The updater: release parsing in `base/update`, the download and install in
  `ui/update`.
- Logging, HTTP or a shared extension → `base`. Nothing in `base` may depend on
  a module above it.

## The rules that surprise people

- Nothing is renamed or optimized in a release build, only shrunk. Stream
  resolution reaches NewPipe, Rhino and Ktor by reflection, so the ProGuard rules
  are in `legato/app/proguard-rules.pro` on purpose.
- Glass is a mode, not a flag. `GlassMode` in `settings` drives one material set
  in `uicore`; the player keeps its artwork colours in every mode.
- The local profile photo is copied into app storage. The picked URI's grant can
  be withdrawn, and the photo would go blank with it.

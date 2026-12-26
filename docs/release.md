# Release

## The version

`version` at the root holds three numbers, nothing else. The `versionCode` is
derived from them so it always rises with the version:

```
8.2.11 -> 8 * 10_000 + 2 * 100 + 11 = 80211
0.0.0  -> 1  (Android rejects a versionCode of 0)
```

`0.0.0` is the development version; the workflow refuses to release it.
`LEGATO_VERSION` overrides the file for a local build without touching it, which
is how the updater is tried without publishing.

## Debug builds

A debug build installs under `com.grayguava.legato.debug`, so it sits beside a
released copy: two apps signed with different keys cannot update one another. It
reports version 0.0.1 (`BuildConfig.VERSION_NAME` in `:legato:ui`), so every
published release reads as newer.

It accepts a release apk and skips the signing comparison it cannot win. Android
still refuses to install a release-signed apk over it, and the app reports that
as `UpdateError.SIGNATURE`. That is the expected outcome, not a bug.

## Signing

`assembleRelease` reads the key from four environment variables:

- `LEGATO_KEYSTORE` — path to the keystore.
- `LEGATO_KEYSTORE_PASSWORD`
- `LEGATO_KEY_ALIAS`
- `LEGATO_KEY_PASSWORD`

With none of them, a local release build falls back to the debug key. It
installs, but it can neither update a published release nor be updated by one.
CI never gets that far: `.github/scripts/release/sign-env.sh` requires all
four secrets and fails the build without them, so a published apk is never
debug-signed. The key itself is not in the tree.

The release build shrinks and optimizes but renames nothing
(`-dontobfuscate`), so stack traces in the diagnostics log stay readable. The
libraries stream resolution reaches by reflection keep their rules in
`:legato:source`'s consumer rules. Room database constructors are kept
explicitly in `legato/app/proguard-rules.pro`: Room creates them reflectively
by name at startup, and R8 otherwise strips the unused no-arg constructor and
crashes first launch.

## The workflow

`.github/workflows/release.yml` runs on a push to `main` that changes `version`,
or by hand from the Actions tab.

1. **Preflight** reads the version, refuses `0.0.0`, and refuses a tag that
   already exists.
2. **Test** runs `./gradlew testDebugUnitTest`.
3. **Release** decodes the key, builds `:legato:app:assembleRelease`, verifies
   the signatures and the asset checksums, and collects the assets.
4. It creates a **draft** release with the apks attached.

When a person publishes the draft, `.github/workflows/discord-release.yml`
announces it on Discord. It triggers on the release being published, not on
the draft being created, so the post never precedes the draft going live.
The announcement posts the release notes with the Internal and Docs sections
(and any section that only says nothing) stripped out.

Nothing rewrites the README on publish. Its badges point at the releases pages,
and shieldcn reads the latest version and the download count from GitHub itself.

Nothing is published automatically. `/releases/latest` only moves when a person
publishes the draft, and that endpoint is the feed the in-app updater reads. So
a broken build leaves a draft, not a bad latest.

## The notes

`.github/RELEASE_TEMPLATE.md` is the draft of the next release, not a blank
form. Add the line as work lands, so the notes are written from what was
actually shipped instead of remembered later. `release.yml` copies the file
into the draft as it stands, replacing `<commit>` and `<previous>`.

**Highlights** comes first, two or three lines a person would repeat: the
thing they would notice, not a second list of the changes below it. Concrete
beats clever — "stacked stones for Chill, a bolt for Energize" says more than
"new mood experience".

Write each line the way you would say it out loud: what changed on screen,
not the class that changed. The commit and the diff hold the detail.

The template also carries Internal, Docs and Security sections, for the
GitHub release page. The in-app notes parser (`base/update/ReleaseNotes.kt`)
hides Internal, Docs and Security, and the Discord announcement skips
Internal and Docs, so machinery changes — dependency bumps, refactors,
migrations — are recorded under Internal for the release page without
reaching phones. If one ever needs a user-facing line, it goes under
whichever rendered heading fits.

## Assets

Two apks, named by `.github/scripts/release/assets.sh`:

```
arm64-v8a.apk
universal.apk
```

The armeabi-v7a and x86_64 builds are dropped; a phone without arm64 gets the
universal apk, which is the updater's fallback. Names are bare and constant
across releases, so `/releases/latest/download/arm64-v8a.apk` always downloads
the newest build. The updater accepts bare names first and the old versioned
`legato_<version>_<arch>.apk` form as legacy, marked `TODO(legacy-assets)` in
`base/update/Release.kt` — remove that branch once bare names have shipped for
a few releases.

Each apk has one checksum asset beside it, `<apk>.sha256`, holding that apk's
SHA-256. Nothing else is attached. `verify-checksums.sh` checks the set after a
build; run it locally if you want to see what the updater will compare against.

## What the updater reads

`base/update/Release.kt` picks the apk by ABI, falling back to `universal`. For
the checksum it tries the apk's own `<apk>.sha256`, then `<stem>.sha256`, then a
single checksum listing in the release. A line may be a bare hash or carry a
filename separated by a hyphen or underscore, and a binary marker `*` is
stripped.

The download must match that hash, carry the package the installed app expects,
be newer than the installed version, and be signed with the same key. Any
mismatch deletes the file and surfaces an `UpdateError` in the Updates page;
`ui/update/ApkCache.kt` and `ui/update/UpdateStore.kt` hold that path.

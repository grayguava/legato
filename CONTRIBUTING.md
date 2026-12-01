# Contributing

Legato is a Kotlin and Jetpack Compose app for Android. Ten Gradle modules, no
backend of its own. This file is the whole path from a clone to a merged change.

## What you need

- JDK 17 or newer. The build compiles for Java 17.
- The Android SDK with platform 37, which the app compiles against. It runs on
  Android 8.0 (API 26) and up.
- Git, and a phone or emulator on Android 8.0 or newer.

The build finds the SDK through `ANDROID_HOME`, or through `local.properties`
with `sdk.dir=`. Gradle arrives with the wrapper; you do not install it.

## Build and run

```
git clone https://github.com/grayguava/legato.git
cd legato
./gradlew :legato:app:assembleDebug
```

The debug apks land under `legato/app/build/outputs/apk/debug/`. On Windows the
project has a script that builds them and copies one per architecture into
`bin\debug\`:

```
.\.localscripts\buildDebug.bat
adb install bin\debug\arm64-v8a.apk
```

The first build downloads Gradle 8.11.1 and the dependencies, so it takes a few
minutes. Later builds are incremental.

A debug build installs under `com.grayguava.legato.debug` and reports version
0.0.1, so it can sit beside a released copy and the in-app updater can be
walked without publishing anything. Android still refuses to install a
release-signed apk over it; that refusal is expected. `docs/release.md` has the
details.

## A version of your own

The version comes from `version` at the root. To build a different one without
touching that file:

```
LEGATO_VERSION=1.0.5 ./gradlew :legato:app:assembleDebug
```

`buildDebug.bat -Version 1.0.5` is the same thing on Windows.

## Tests

```
./gradlew testDebugUnitTest
```

It runs every module's suite, and CI runs the same task before it builds a
release.

The design tests are contracts, not snapshots to refresh. Do not edit
`LibraryDesignScreenshotTest` or the equalizer design to make a change pass. If
a screen really did change on purpose, say so in the pull request.

## The shape of a change

- One logical change per commit and per pull request. A fix and a rename do not
  share one.
- Conventional, lowercase, ASCII hyphen:

```
feat(updates): show the build as a table
fix(lyrics): keep the synced line after a seek
docs: add the contributor guide
chore(release): 1.1.0
```

  The subject says what changed for a listener or a developer. The body says why,
  and what the change costs.
- No amending a commit that has been pushed, and no force-push.
- Match the code around you. Public declarations carry KDoc; a comment explains
  why, never what the next line already says.

## Where documentation goes

- **Users** read the [wiki](https://github.com/grayguava/legato/wiki): installing,
  accounts, the player, network, settings, troubleshooting. A change in behaviour
  updates its page there.
- **Builders** read this file. A change to the toolchain or the build commands
  updates it.
- **Architecture and the release process** live in `docs/`, next to the code they
  describe. A change to the module layout, the update protocol or the release
  workflow updates those files in the same commit.

Do not put internals in the wiki. It has no review and its history is separate
from this one's, so a page there contradicts the tree after a refactor.

## More

- [`docs/architecture.md`](docs/architecture.md) — the modules, what each holds,
  which way the dependencies point.
- [`docs/release.md`](docs/release.md) — the version, signing, the release
  workflow and the asset the updater reads.

<div align="center">

# Legato

### A music player for the YouTube Music catalogue

<p align="center">
  <a href="https://github.com/grayguava/legato/releases"><img src="https://shieldcn.dev/badge/Android-8.0+.svg?variant=outline&size=default&logo=ri%3ABsAndroid&logoColor=22c55e&valueColor=6E7781&labelTextColor=848D97" alt="Android 8.0+" height="28"></a>
  <a href="https://github.com/grayguava/legato/releases"><img src="https://shieldcn.dev/github/grayguava/legato/release.svg?variant=outline&logo=lu%3ATag&logoColor=848D97&valueColor=6E7781&labelTextColor=848D97" alt="Latest release" height="28"></a>
  <a href="https://github.com/grayguava/legato/releases/latest"><img src="https://shieldcn.dev/github/grayguava/legato/downloads.svg?variant=outline&logoColor=848D97&valueColor=6E7781&labelTextColor=848D97" alt="Downloads" height="28"></a>
  <a href="https://discord.gg/nHzRAXxNZ"><img src="https://shieldcn.dev/badge/Join%20us%20on-Discord.svg?variant=outline&logo=discord&logoColor=5865F2&valueColor=6E7781&labelTextColor=848D97" alt="Join us on Discord" height="28"></a>
</p>

<p align="center">
  Latest signed APK. Android 8.0 or newer. Other architectures are on the
  <a href="https://github.com/grayguava/legato/releases">releases page</a>.<br/>
  Sideloading requires enabling <b>Install unknown apps</b> for whichever app you download it with.
</p>

[Features](#features) ·
[Build it yourself](#build-it-yourself) ·
[Privacy](#privacy) ·
[License](#license)

</div>

<p align="center">
  <img src="assets/mockups/main_demo.webp" alt="The artist page, lyrics and player, side by side" width="100%">
</p>

Free music player for the YouTube Music catalogue, sign in only if you want
your likes and playlists.

| Bottom dock | Lyrics | Player |
|:---:|:---:|:---:|
| <img src="assets/mockups/bottom_dock.webp" alt="Bottom dock" width="100%"> | <img src="assets/mockups/lyrics_screen.webp" alt="Lyrics" width="100%"> | <img src="assets/mockups/player_controls.webp" alt="Player controls" width="100%"> |
| **Bottom dock**<br>The mini player and the Home and Library pill, floating over the page. | **Lyrics**<br>The line being sung stays sharp; the rest fades back. | **Player**<br>Codec line, like, scrubber, transport and the output row. |

## Features

<table>
  <tr>
    <td width="50%" valign="top">

#### Playback
- Search, browse and play tracks and videos from YouTube Music
- Background playback with lockscreen and Android Auto controls
- Queue, radio and smart shuffle
- Local music on this phone, alongside the catalogue
- Sleep timer, skip silence and crossfade where the audio layer allows
- Local songs can become a ringtone or notification sound

</td>
    <td width="50%" valign="top">

#### Downloads & cache
- Keep a song, playlist or album on this phone and play it offline
- Download quality set per network, so one started on mobile data is smaller, not refused
- Parallel downloads: 0, 2, 4, 6 or 8 at once
- A playlist's download button pauses and resumes the lot
- 1 GB song cache by default, and cached songs keep their lyrics offline

</td>
  </tr>
  <tr>
    <td width="50%" valign="top">

#### Library & account
- Sign in only if you want: your likes and playlists follow your account
- Liked Music, plus local and YouTube Music playlists in one library
- Import a playlist by pasting its YouTube Music link
- Replay and Wrapped from your listening history
- Sharper covers from Apple Music (up to 3000px), Deezer or the Cover Art Archive

</td>
    <td width="50%" valign="top">

#### Lyrics
- Synced and word-by-word lyrics from several sources, in your order
- YouTube captions and YouTube Music's own lyrics text included
- Romanization above Japanese lyrics
- Lyrics offset, and a preference for word-synced where a song has it

</td>
  </tr>
  <tr>
    <td width="50%" valign="top">

#### Audio
- Equalizer with AutoEq headphone presets
- Loudness normalization toward YouTube's reference level
- Stream quality set per network in Settings > Audio quality
- Codec and output details on the player

</td>
    <td width="50%" valign="top">

#### Interface
- Liquid glass panels, sheet motion and animated icon buttons
- Performance mode and a reduce-blur switch in Appearance
- Home-screen widget: cover, title and transport controls
- Settings search from one box under the title

</td>
  </tr>
</table>

## Build it yourself

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

You need a JDK and an Android SDK to build. A push that changes the `version`
file runs `.github/workflows/release.yml`, which tests the tree, signs with the
`LEGATO_KEYSTORE` secrets and leaves a draft release with the APKs.

[CONTRIBUTING.md](CONTRIBUTING.md) has the setup, the tests and the commit
rules. [docs/](docs/) has the module layout and the release process; the
[wiki](https://github.com/grayguava/legato/wiki) is the user guide.

## Privacy

No ads, no account needed, no telemetry. Legato ships no analytics SDK, no crash
reporter and no usage counter, and there is no toggle that turns one on later.
Nothing about your listening is collected for us, and there is no server of ours
in the path.

Signing in is optional and only reaches your own likes and playlists. Streams
and artwork come from the catalogue, so that traffic is between you and YouTube,
as with any player.

## Disclaimer

The screenshots show real albums, artists and songs to show the app as it's
used. Cover art, names and recordings belong to their owners. Legato isn't
affiliated with or endorsed by YouTube, Google or any artist or label shown.

Legato hosts no music. It plays the catalogue's own streams, either the public
ones or the ones your signed-in account can reach, and it uploads nothing of
its own.

## License

Legato is licensed under the [GNU General Public License v3.0](LICENSE). Code,
libraries, fonts and data from other projects are listed in
[THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md), as their licences require.

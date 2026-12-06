## What's new

### Highlights

<!-- two or three lines a person would actually repeat, not a changelog -->

- **Find your mood** is on Home: eleven moods, each drawn as its own moving card: stacked stones for Chill, a bolt for Energize, an eye closing for Sleep. Tap one for a page washed in its colour with a shuffle button, or **Show all** for the rest.
- **Explore is gone**: its genres, charts, artists and new releases all live on Home now, so browsing starts in one place.

### Features

- Home carries a **Find your mood** row: eleven drawn, animated cards, and a two-column **Show all** page for the rest.
- Each mood opens on its badge beside its shelf and playlist counts, over a wash of its own colour; **Play** starts a random song from one of its playlists, and the title folds into a glass bar as you scroll.
- Home now puts **Your top artists** straight under Find your mood, and carries **new albums & singles** and the **charts** for every account, signed in or not.
- The Updates page lays the build out as a table and names the download, so the file you get is recognisable.
- After an update, a one-time **What's new** popup shows that release's notes, retried without a connection and kept quiet on a first install.
- Liked Music is one pink thumb card that opens the playlist page itself: signed in, **Local** and **YouTube Music** switch between this phone's likes and the account's, and **Sync to YouTube Music** moves likes across once synced.
- Local music lives on Library's **On this device** page now; Settings no longer carries a folder picker, and every song Android has indexed shows.

### Fixes

- Opening a playlist's search now puts the cursor and the keyboard up at once, instead of waiting for the field to scroll into view.
- Liked Music can no longer be shared.
- Liked Music's **YouTube Music** list now fills in as likes are pushed, and an unlike stays gone, without refreshing the page.
- Turning **Sync to YouTube Music** off no longer copies the account's likes into **Local**; each tab keeps its own list.

### Security

- nothing

### Improvements

- Corners are a quarter sharper across the app, and the covers on Home and the mood pages a little sharper still.
- The menus sit a little darker in Liquid Glass, so their labels read over bright pages without going as opaque as Dynamic blur.
- Home's shelves are spaced more evenly, and a mood's page spaces its rows the same way.
- Genres have a row of their own on Home, after Find your mood, kept to genres proper; names sit under the covers, and a genre's page takes its cover's colour.
- A playlist's **…** and sort buttons both open the app's own glass menu beside the button, instead of a sheet and a plain list.
- A playlist's **Play** is a glass pill like the buttons beside it.
- Searching a playlist opens the field under its controls, on the page itself, instead of a bar of its own; the search button turns into the close.
- Settings > Network > **Service check** now also asks the hosts the updater uses, so a blocked GitHub shows before an update is attempted.
- Clear image cache reports how much space the artwork is using, the same way the song cache does.
- Sorting a local playlist, and its **…** menu, open the app's own glass panel beside the button; Playlists > See all sorts the same way.
- Home drops a shelf whose cards already all appear in a wider one, so Charts' Languages row no longer repeats Featured playlists for you; the wider shelf keeps its extra charts.
- A playlist's cover sits a little lower under the status bar, with more air before the title.
- A local playlist's controls now match a YouTube Music playlist's: **Share**, **Shuffle**, **Play**, **Add songs** and **Search** in one row.
- **Add songs** and **Search** share the same field under the controls: one looks for songs to add, the other looks through the list. **Add songs** also works before the playlist has any songs.
- Library's collections sit in a border-only 2x2 grid over a hairline: Replay, Recents, On this phone and Cached songs.
- Library's playlists are cards now: **New playlist** and **Liked Music** lead the grid, three playlists show on Library itself, and **See all playlists** is the fourth card when there are more.
- Liked Music keeps one cover everywhere: the same artwork on its Library card and page, signed in or out, with likes or without.
- Naming a playlist, new or renamed, uses a filled field inside the popup, with the keyboard already up.
- Every popup's title now sits above a hairline, with its own space, matching the line above the buttons.
- The privacy note in the new-playlist popup is centred and quieter, so it reads as a hint rather than another setting.
- Changing who can see a playlist opens the same kind of popup, with the three choices side by side and the current one marked.
- A playlist that lives only on your YouTube Music account is editable in the app now: **Share** sits beside **Shuffle**, **Add songs** beside **Play**, a long press on a song takes it out, and **Delete playlist** is in the **…** menu.
- **Sync listening history** is a two-way switch in Settings, right on its row, instead of a sheet with two choices.
- Sharing lyrics opens the app's own popup now: the card as it will look, a **Story** / **Card** switch, and **Save**, **Share** and **Close** in one place. Pick the lines on the lyrics page first.
- Sharing your Replay opens the app's own popup now too, with the card as it will be sent and **Save**, **Share** and **Close** in one place.
- Segmented switches are pills now: the track and the chosen segment take half the height, so they read as one capsule.
- Audio quality is picked with a segmented switch on each of Wi-Fi and mobile data, instead of a sheet.
- The **Glass style** and **Recommendations** pills now start under their rows' text, like every other setting.
- The sleep timer is a page of the player's **…** menu now: the countdown, **+5 min** and **Turn off** sit in the panel, instead of rising as a sheet.
- **Lyrics offset** is a page of the player's **…** menu too: the shift, **±0.1 s / ±0.5 s** steps and Reset sit in the panel, instead of a dialog.

### Docs

- A contributor guide and the internals docs now live in the repository.

### Internal

The following dependencies have been updated:

- InnerTubeX v0.7.4 → v0.13.2.
- NewPipeExtractor v0.26.3 → v0.27.1.
- Ktor 3.5.2 → 3.6.2.
- kotlinx-serialization-json 1.11.0 → 1.12.0.
- protobuf-javalite 4.35.0 → 4.36.2.
- quickjs-kt 1.0.14 → quackjs 0.1.4.
- Compose BOM 2026.03.01 → 2026.06.01.
- activity-compose 1.9.3 → 1.13.0.
- lifecycle 2.8.7 → 2.10.0.
- core-ktx 1.15.0 → 1.18.0.
- annotation 1.9.1 → 1.11.0.
- navigation-compose 2.8.5 → 2.9.8.
- media3 1.11.0 → 1.11.1.
- OkHttp 5.3.2 → 5.5.1.
- Okio 3.17.0 → 3.18.2.
- Robolectric 4.17 → 4.18.1.

**Commit**:
```
<commit>
```

**Full Changelog**: https://github.com/grayguava/legato/compare/<previous>...<tag>

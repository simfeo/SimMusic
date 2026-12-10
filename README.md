# Sim Music

A music player for the songs on your phone, built around playing your music by folders.

<a href="https://play.google.com/store/apps/details?id=com.idimus.simmusic"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" alt="Get it on Google Play" height="80"></a>

**Completely free. No ads. No data collection.**

- **Free, all of it:** every feature is included, with no in-app purchases, subscriptions or paid version.
- **No ads:** none in the app, ever.
- **No data collection:** no account, no analytics, no tracking. Sim Music does not even ask for internet access, so your music and settings stay on your phone. See the [privacy policy](PRIVACY.md).
- **Available to everyone:** on [Google Play](https://play.google.com/store/apps/details?id=com.idimus.simmusic), or as an APK from [GitHub releases](https://github.com/simfeo/SimMusic/releases/latest). The source code is right here.

<p>
  <img src="docs/play-store/framed/01_folders.png" alt="Folders list" width="24%">
  <img src="docs/play-store/framed/03_player.png" alt="Full player" width="24%">
  <img src="docs/play-store/framed/06_widget.png" alt="Home screen widget" width="24%">
  <img src="docs/play-store/framed/07_albums_dark.png" alt="Albums in dark theme" width="24%">
</p>

## What works

**Folders**
- Every music folder in one list, with its path and album art. One tap plays the whole folder.
- Optional tree view, where playing a folder also plays its subfolders.
- Sort folders by name or by full path.

**Library**
- Tracks, Albums, Artists, Folders and Playlists on a bottom bar, within thumb reach.
- Letter bar: drag along the side to jump through the alphabet of your language.
- Natural sorting that ignores case and accents and puts "Track 2" before "Track 10".
- Search across tracks, albums, artists and playlists.

**Playlists**
- Finds the playlist files already on your phone: M3U, M3U8 and PLS.
- Create playlists and add or remove tracks. They are saved as plain M3U8 files in a folder you
  choose, so other players can read them. PLS playlists are play-only.

**Player**
- Mini player and full player with seek bar, shuffle, repeat and queue.
- Swipe the album art to change track, swipe down to close.
- Notification, lock screen, Bluetooth and headset controls.

**Select and manage**
- Long-press to select several tracks, folders, albums or artists, then play, share or delete them.
- Track menu with details, share, set as ringtone and delete.

**Widget and Android Auto**
- Resizable home screen widget with playback controls; make it taller to see what plays next.
- Browse and search your library in the car, with album art.

**Look and languages**
- Eight accent colors, light and dark theme.
- English, German, Spanish, French, Italian, Japanese, Korean, Portuguese, Ukrainian and Chinese.

Needs Android 10 or newer.

## Build

```bash
./gradlew assembleDebug
```

## License

PolyForm Noncommercial 1.0.0, see [LICENSE.md](LICENSE.md). Free for personal and other noncommercial use; commercial use needs separate permission.

## Privacy

Sim Music collects no data and has no internet access. See [PRIVACY.md](PRIVACY.md).

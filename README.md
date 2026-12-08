# Cybersonic

**A cyberpunk-styled Subsonic/Navidrome client for Android.** Acid yellow on perfect OLED black — art first, chrome never.

Cybersonic connects to any [Navidrome](https://www.navidrome.org) or Subsonic-compatible music server and lets you browse and stream your library from your phone. No accounts, no cloud, no telemetry — your server, your music, your screen.

> **Status:** Alpha (v0.1.0). Core browsing and playback work; advanced features (offline caching, queue editing, gapless playback) are on the roadmap.

![Screenshot placeholder — Artists grid](replace-with-real-screenshot.png)

---

## Features

### Working today
- **Server profiles** — connect to any Navidrome or Subsonic-compatible server, test the connection, save profiles locally (stored via DataStore on-device)
- **Artists tab** — alphabetical album-artist browsing with a grid/list toggle, circular artist art with initial-letter fallbacks
- **Artist pages** — hero image, discography, album and song counts
- **Albums tab** — full library browsing with cover art and search
- **Album detail** — track list with durations; tap any track to start playback from there
- **Streaming playback** — Media3-based playback engine with a persistent Now Playing bar and a full-screen Now Playing sheet
- **Background playback** — media notification so audio keeps rolling when the app is backgrounded
- **Edge-to-edge UI** — no action bar, tabs at the top, pure black theme tuned for OLED panels

### Planned
- Offline downloads and caching
- Queue editor and shuffle
- Playlists support
- Landscape/tablet layouts
- Multiple server quick-switching

---

## Requirements

- Android 10+ (API 29)
- A reachable Navidrome or Subsonic-compatible server on your network (or exposed via HTTPS)
- Server credentials (username + password / token)

Cleartext HTTP connections are currently permitted for LAN servers. If your server is exposed to the internet, use HTTPS.

---

## Tech stack

Built clean, no legacy Views, no bloat:

- **Kotlin** + **Jetpack Compose** (Material 3, fully custom cyberpunk color scheme)
- **Media3** — playback engine and media session handling
- **Coil** — async cover art loading
- **kotlinx.serialization** — JSON parsing for the Subsonic API
- **DataStore** — server profile persistence
- **GitHub Actions** — CI builds a signed release APK on every push to `main`

---

## Getting the app

Grab the latest APK from the [**Releases**](https://github.com/TragicalRemixed/Cybersonic/releases) page and install it on your device (you may need to allow installs from unknown sources).

## Building from source

```bash
git clone https://github.com/TragicalRemixed/Cybersonic.git
cd Cybersonic
./gradlew assembleDebug
```

The debug APK lands in `app/build/outputs/apk/debug/`.

For a **signed release build**, the signing config reads credentials from environment variables:

```bash
export KEYSTORE_FILE=/path/to/release.keystore
export KEYSTORE_PASSWORD=********
export KEY_ALIAS=flamecast

./gradlew assembleRelease
```

CI injects these automatically from repository secrets; local builds just need the same three variables.

## Project structure

```
app/src/main/java/com/flames/flamecast/
├── MainActivity.kt          # App shell: tabs, navigation, theme
├── data/                    # Models, Subsonic API, server repository
│   ├── SubsonicApi.kt
│   ├── SubsonicModels.kt
│   └── ServerRepository.kt
├── playback/                # Media3 playback service
├── ui/
│   ├── AppViewModel.kt      # Single source of truth for UI state
│   └── screens/             # Artists, Albums, Album detail, Artist page,
│                            # Settings, Now Playing bar + sheet
└── ...
```

---

## FAQ

**Is my server touched / modified?**
No. Cybersonic uses read-only Subsonic API endpoints (`ping`, `getArtists`, `getAlbumList2`, `search3`, `getCoverArt`, streaming endpoints). Nothing on your server gets changed.

**Why can't I install over my old copy?**
If you previously installed a build signed with a different key, uninstall first. Apps signed differently can't replace each other.

**The name?**
Cyberpunk aesthetics + Subsonic protocol = Cybersonic. It's a name you can read off a Blade Runner billboard.

---

## License

TBD — pick one before v0.1.0 ships. (MIT or GPLv3 are the usual suspects for FOSS Android clients.)

## Credits

Built by Flames ([@TragicalRemixed](https://github.com/TragicalRemixed)), with architectural abuse of an AI assistant who never asked for this. Powered by Navidrome's excellent Subsonic API.

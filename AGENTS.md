# AGENTS.md — Cybersonic Project Brain

> Portable project memory for AI coding agents (Lumo Code, etc.) working on this repo.
> Maintained by Flames (solo dev, first-time Android developer).

## What this app is

**Cybersonic** is a de-googled Android client for a self-hosted **Navidrome** music server, speaking the **Subsonic/OpenSubsonic API**. Hard requirements:

- **Zero Big Tech dependencies** — no Google servers, no analytics, no Firebase, no proprietary blobs beyond what Android itself forces
- Targets a privacy-focused user running their own server (Navidrome) on their LAN/home network
- **Offline-first** is the core philosophy (see roadmap below)
- UI is **cyberpunk-themed**: OLED-perfect black background, acid yellow (#F3E600) primary, neon teal (#55EAD4) for descriptions/secondary text, crimson (#C5003C) tertiary. Custom palette in `MainActivity.kt` (`FlamecastColors`), applied via Material 3 dark color scheme

**Repo:** https://github.com/TragicalRemixed/Cybersonic — solo developer, builds run via GitHub Actions (`gradle assembleRelease`).

**Communications preference:** the maintainer likes informal, playful tone (Cyberpunk/Night City merc slang, "choom"/"gonk"/"preem"), honesty over sugar-coating, and plain-language explanations — he is learning Android development as he goes. Explain *why*, not just what.

## Repo layout (key files)

```
app/src/main/java/com/flames/flamecast/
├── MainActivity.kt            — entry point, theme, tab navigation, album/artist routing
│                                 (v0.7.0-era: navigation by ID state + BackHandler stack)
├── ui/
│   ├── AppViewModel.kt         — single AndroidViewModel, all app state (UiState), data loading
│   └── screens/
│       ├── ArtistList.kt       — artists tab (grid/list toggle)
│       ├── LibraryScreen.kt    — albums wall + search
│       ├── ArtistPage.kt      — artist detail: hero image, releases grouped by ReleaseType
│       ├── AlbumDetailScreen.kt — album hero, Play pill, tracklist w/ playing highlight
│       ├── SettingsScreen.kt   — servers CRUD + playback cache size dropdown (1/2/5/10 GB)
│       ├── NowPlayingBar.kt / NowPlayingSheet.kt — mini player bar + full-screen sheet
│       └── (theme lives in MainActivity.kt — FlamecastTheme)
├── data/
│   ├── SubsonicModels.kt       — kotlinx-serialization models (Artist, Album, Song, responses)
│   ├── ServerProfile.kt        — ServerProfile + ServerRepository (DataStore) + URL builders
│   │                             + STABLE deterministic auth (see Auth section — critical!)
│   ├── MusicRepository.kt      — retrofit/SubsonicApi wrapper (not reviewed by prior assistant)
│   └── CybersonicDatabase.kt   — Room DB "the notebook": offline library (v2 schema)
└── playback/
    └── PlaybackService.kt      — Media3 MediaSessionService: ExoPlayer, SimpleCache,
                                  scrobble-on-natural-track-end
```

## Architecture (as of v0.2.0)

Single-activity Compose app, one ViewModel (`AppViewModel`) exposing an immutable `UiState` via `StateFlow`. Navigation is manual state flags (`openAlbumId`/`openArtistId` as `rememberSaveable`), not a navigation library — intentional simplicity.

**Offline-first data flow (the "notebook" pattern):**
1. On app open / profile arrival: **read Room DB instantly** → populate UI immediately (works fully offline)
2. Then attempt network refresh (`loadLibrary()`); on success, **write back to Room** (write-behind)
3. On failure (offline), silently keep the notebook data on screen — no error walls

**Room schema (CybersonicDatabase, version 2, `fallbackToDestructiveMigration`):**
- `artists` — ArtistEntity (keyed `serverKey|artistId`)
- `albums` — AlbumEntity; genres and releaseTypes stored as **semicolon-joined strings** (no TypeConverters by choice)
- `songs` — SongEntity, tracklists saved per-album when the user opens an album
- `artist_bios` — ArtistBioEntity, biography saved when an artist page is fetched
- All rows scoped by `serverKey` = `baseUrl|username` (lowercased baseUrl) so multiple servers never mix
- Mappers (`toEntity`/`toModel`) live in CybersonicDatabase.kt; UI only ever sees the Subsonic data classes

**Derived data:** artist discography pages are NOT stored separately — they're derived by querying the albums table by `artistId`. Artist play counts are derived client-side by summing album playCounts per artistId (the artist index endpoint doesn't send them).

**Playback (Media3 / ExoPlayer):**
- `PlaybackService` (MediaSessionService), full queue enqueued for gapless playback
- **SimpleCache** playback cache in `cacheDir/playback_cache`, LRU evictor, size configurable in Settings (1/2/5/10 GB, stored via `AppSettings` SharedPreferences, default 2 GB). Size applies on next service start (next app launch)
- `CacheDataSource` wraps the HTTP upstream; `FLAG_IGNORE_CACHE_ON_ERROR`
- Cache changes require next-launch restart; shrinking auto-evicts oldest
- Scrobbling: authenticated scrobble URL smuggled in each MediaItem's `requestMetadata.extras` (key `scrobble_url`); fired only on natural track completion (MEDIA_ITEM_TRANSITION_REASON_AUTO or STATE_ENDED) via background OkHttp thread; failures swallowed
- Known limitation: partially-listened tracks are only partially cached

**Cover art:** Coil image loading; `MainActivity` implements `ImageLoaderFactory` with a **250 MB disk cache** (`cacheDir/covers`, `respectCacheHeaders(false)`). Covers only cache once actually viewed (lazy loading).

## ⚠️ CRITICAL: Stable auth (do not regress this)

`ServerRepository.authParams()` uses a **deterministic salt**: `md5("flamecast-salt:" + password).take(12)`, token = `md5(password + salt)`, appended to every stream/cover/scrobble URL. This is deliberate: identical URLs across sessions are what makes Coil's disk cache (and the playback cache) hit across app restarts. Earlier iterations used per-call random salts (broke cover caching) then a RAM cache (broke on app restart). If you change auth, cover art and playback caching silently break offline. Password change ⇒ salt changes ⇒ old cached URLs orphaned — acceptable, understood tradeoff.

Scrobble uses `submission=true`; client name is `c=Flamecast` (may be renamed to Cybersonic someday).

## Conventions

- **Version headers**: every file starts with `// Filename.kt — vX.Y.Z` plus a changelog comment of notable changes per version
- **The maintainer prefers COMPLETE full-file replacements** — no surgical diffs/patches. He's a beginner and mis-applies partial edits (this caused several broken builds). Any code delivery should be a full file he can select-all → paste
- File bumps: AppViewModel is at v0.8.0 (offline pages), PlaybackService v0.3.0, SubsonicModels v0.2.0, CybersonicDatabase v2
- Runtime config: `AppSettings` (SharedPreferences `app_settings`) holds `cache_size_gb`; server profiles in DataStore via kotlinx-serialization JSON
- CI: GitHub Actions runs `gradle assembleRelease --no-daemon`; Kotlin 2.1.0, KSP 2.1.0-1.0.29 (must match Kotlin), version catalog in `gradle/libs.versions.toml`, Media3 1.5.1, Room 2.6.1, Compose BOM via `libs.plugins.kotlin.compose`
- UI text in English; slang welcome in comments

## Current state & roadmap

**v0.2.0 (in progress) — full offline functionality. Shipped so far:**
- ✅ Offline metadata: full library (artists + albums + genres + playcounts) in Room, instant offline open, survives restart
- ✅ Offline covers (viewed ones), via stable auth + Coil disk cache
- ✅ Offline artist pages (derived) + bios
- ✅ Offline tracklists for previously-opened albums
- ✅ Playback cache: streamed songs replay offline (2 GB default, configurable)
- ✅ Settings: servers CRUD + cache size dropdown (flat page: servers on top, cache below — maintainer prefers NO section sub-grouping yet)

**Remaining for v0.2 (not yet started):**
- ⬜ **Explicit downloads** (Media3 DownloadService): pin albums/songs permanently, non-evictable, with download UI buttons — "cache = automatic but disposable; downloads = manual but guaranteed"
- ⬜ **Offline scrobble queue**: scrobbles fired while offline are currently DROPPED; need a persistent queue flushed on reconnect (considered part of v0.2.3)
- Future niceties: cache usage display ("1.2 GB of 5 GB used"), cover prefetcher, search against local Room data

**Known accepted limitations:**
- Album pages for albums never opened before show empty tracklist offline (expected until downloads)
- Album.added/released fields: `SubsonicModels.kt` had a duplicated `year` property incident in one pasted version — if compilation complains, check for duplicate fields in Album
- DB migrations are destructive (bump version = wipe + resync on next online open) — acceptable while pre-release

## Past debugging history (so it doesn't repeat)

- KSP version must match Kotlin version; plugin version declared ONLY in `libs.versions.toml` + alias in `app/build.gradle.kts` (a stale copy in `settings.gradle.kts` pluginManagement once shadowed it)
- `abstract fun libraryDao(): LibraryDao()` — no parens on the return type (typo caused "Expecting member declaration" at col 42-43)
- `onDismissRequest` — capital D (typo survived two pushes)
- Half-applied edits are the #1 build-breaker: full-file delivery style prevents them

## Build/test workflow

Maintainer develops on macOS, repo inside a **ProtonDrive-synced folder** — beware: only one machine should write at a time (git + cloud sync corruption risk). Testing is manual on-device: airplane-mode gauntlets for offline features (cold boot offline, force-close reopen offline, offline replay of cached tracks). No unit/instrumented tests exist yet.

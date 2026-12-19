# AGENTS.md — Cybersonic Project Brain

> Portable project memory for AI coding agents working on this repo.
> Maintained by Flames (solo dev, first-time Android developer).
> Last refreshed: v0.2.0 shipped (offline complete).

## What this app is

**Cybersonic** is a de-googled Android client for a self-hosted **Navidrome** music server, speaking the **Subsonic/OpenSubsonic API**. Hard requirements:

- **Zero Big Tech dependencies** — no Google servers, no analytics, no Firebase
- Privacy-focused user running own Navidrome on LAN/home network
- **Offline-first** is the core philosophy
- UI: cyberpunk — OLED-perfect black, acid yellow (#F3E600) primary, neon teal (#55EAD4) secondary, crimson (#C5003C) tertiary. Palette in `MainActivity.kt` (`FlamecastColors`), Material 3 dark scheme
- Custom mono font: **Share Tech Mono** via `CyberMono` (ui/theme/CyberFonts.kt) — never use `FontFamily.Monospace` directly

**Repo:** https://github.com/TragicalRemixed/Cybersonic — solo dev. CI via GitHub Actions.
**Local path (current machine):** `/Users/simonflames/Documents/Cybersonic` (plain clone — NOT in ProtonDrive anymore; the ProtonDrive copy was a 2-machine sync hazard).

**Communications preference:** informal, playful (Cyberpunk/Night City merc slang, "choom"/"gonk"/"preem"), honesty over sugar-coating, plain-language explanations. Explain *why*, not just what.

## Repo layout (key files)

```
app/src/main/java/com/flames/flamecast/
├── MainActivity.kt            — entry point, theme, tab navigation (Artists/Albums/Settings),
│                                 navigation by ID state + manual BackHandler stack, Coil ImageLoaderFactory
├── ui/
│   ├── AppViewModel.kt         — single AndroidViewModel, all app state (UiState), data loading,
│   │                             downloads bridge, scrobble flush
│   └── screens/
│       ├── ArtistList.kt       — artists tab (grid/list toggle, sort persisted)
│       ├── LibraryScreen.kt    — albums wall + search
│       ├── ArtistPage.kt       — artist detail: hero, discography grouped by releaseType, bio
│       ├── AlbumDetailScreen.kt — album hero, PLAY + VAULT buttons, per-disc blocks, track rows
│       ├── SettingsScreen.kt   — servers CRUD + playback cache size dropdown (1/2/5/10 GB)
│       ├── NowPlayingBar.kt / NowPlayingSheet.kt — mini bar + full-screen sheet
│       ├── FilterSortBar.kt    — sort dropdown UI
│       └── NowPlayingScreen.kt
├── ui/theme/CyberFonts.kt      — CyberMono = Share Tech Mono
├── data/
│   ├── SubsonicModels.kt       — kotlinx-serialization models (Artist, Album, Song w/ userRating, playCount)
│   ├── ServerProfile.kt        — ServerProfile + ServerRepository (DataStore) + URL builders
│   │                             + STABLE deterministic auth (see Auth section — critical!)
│   ├── MusicRepository.kt      — retrofit/SubsonicApi wrapper
│   ├── SubsonicApi.kt          — Retrofit interface
│   ├── AppSettings.kt          — SharedPreferences: cache_size_gb, artist_sort
│   └── CybersonicDatabase.kt   — Room DB "the notebook" (v4): artists, albums, songs,
│                                 artist_bios, scrobble_queue + DAO + mappers
└── playback/
    ├── PlaybackService.kt      — Media3 MediaSessionService: ExoPlayer, CacheDataSource,
    │                             scrobble-on-natural-end (+ queue on failure), ScrobbleFlusher
    ├── PlaybackCache.kt        — SHARED SimpleCache singleton (one cache for stream + downloads)
    └── DownloadTracker.kt      — Media3 DownloadManager singleton: vault queue, state map
```

## Architecture (v0.2.0 — offline complete)

Single-activity Compose app, one ViewModel (`AppViewModel`), immutable `UiState` via `StateFlow`. Navigation is manual state flags (no navigation library) — intentional simplicity.

**Offline-first data flow ("notebook" pattern):**
1. On app open / profile arrival: **read Room DB instantly** → populate UI (works fully offline)
2. Then attempt network refresh (`loadLibrary()`); on success **write back to Room**
3. On failure (offline): silently keep notebook data on screen

**Room schema (CybersonicDatabase, version 4, `fallbackToDestructiveMigration`):**
- `artists`, `albums`, `songs`, `artist_bios` — the notebook (mappers toEntity/toModel)
- `scrobble_queue` — offline plays awaiting delivery (id auto, url, createdAt)
- All library rows scoped by `serverKey` = `baseUrl|username` so servers never mix
- Artist discographies **derived** (albums by artistId), not stored separately

**Playback (Media3 1.5.1):**
- `PlaybackService` (MediaSessionService), full queue enqueued, gapless
- **PlaybackCache** — SHARED SimpleCache singleton in `cacheDir/playback_cache`, LRU evictor, size from AppSettings (default 2 GB, applies next app launch)
- **Downloads (vault)** — `DownloadTracker` + Media3 `DownloadManager`: queues album tracks (all discs), each stored with `customCacheKey = song.id`. **DownloadManager executor is critical**: empty lambda = downloads never run (learned the hard way). Ctor in 1.5.1: `DownloadManager(ctx, dbProvider, cache, upstreamFactory, executor)` — no Builder.
- **Cache-key contract (CRITICAL):** downloads stored under key `song.id`; playback must look up the same key → `songToMediaItem()` sets `.setCustomCacheKey(song.id)`. Without it, offline playback misses the vault and tries the network (black play button in the dark).
- **Download state:** `DownloadTracker.currentStates()` = union of active downloads + completed rows from `downloadIndex.getDownloads(Download.STATE_COMPLETED)` (single Int state, NOT IntArray — 1.5.1; the IntArray overload is newer). Completed tracks leave `currentDownloads` — if you only enumerate active ones, a finished album drops out of the map and the button reverts to "download". `DownloadState.tracksQueued = active.size + completed`, `tracksDownloaded = completed`.
- **Scrobbling:** authenticated scrobble URL smuggled in MediaItem `requestMetadata.extras` (`scrobble_url`), fired only on natural completion (AUTO transition / STATE_ENDED). On failure (offline) → **enqueue into Room `scrobble_queue`**. Flush via `ScrobbleFlusher.flush(ctx)` — called at ViewModel init and after a successful `loadLibrary()`. Flush stops at first failure (still offline) and leaves rest queued. Scrobble uses `submission=true`.

**Cover art:**
- Coil ImageLoaderFactory in MainActivity: 250 MB disk cache (`cacheDir/covers`), `respectCacheHeaders(false)`
- Stable (deterministic) auth makes cover URLs identical across sessions → disk cache hits offline
- **Vault prefetches covers**: `downloadAlbum()` warms Coil with album cover + song covers via `coil.Coil.imageLoader(ctx).enqueue(...)`
- **NowPlaying cover uses the ALBUM-level coverArt** (resolved via `song.parent` → album id → album coverArt), because album page renders/caches the album id's URL; song-level `coverArt` ids DIFFER on Navidrome (e.g. `al-…` vs a hash + suffix) → song id URL = cache miss offline. `coverMap` in AppViewModel built in `playQueue` with album-level fallback.

**Playback queue specifics:**
- Track IDs: `song.id` = mediaId = customCacheKey everywhere
- `playQueue()` builds `coverMap` from album-level coverArt via `song.parent`

## ⚠️ CRITICAL: Stable auth (do not regress)

`ServerRepository.authParams()` uses a **deterministic salt**: `md5("flamecast-salt:" + password).take(12)`, token = `md5(password + salt)`, appended to every stream/cover/scrobble URL. Identical URLs across sessions = Coil disk cache and playback cache hit offline. Random salts (early versions) broke cover caching; RAM-cached salts broke on restart. Password change ⇒ salt change ⇒ old cached URLs orphaned (accepted tradeoff). Client name `c=Flamecast`.

## ⚠️ Media3 1.5.1 API traps (we burned many CI cycles here)

**ALWAYS check the 1.5.1 API — docs on the web describe NEWER versions.** Lessons learned, in order of pain:

| Thing | 1.5.1 reality |
|---|---|
| offline classes | `androidx.media3.exoplayer.offline.*` (NOT `androidx.media3.offline.*`; NO separate `media3-exoplayer-offline` artifact — it doesn't exist) |
| DownloadManager ctor | `(context, databaseProvider, cache, upstreamFactory, Executor)` — NO Builder (Builder is newer). The Executor RUNS downloads; empty lambda = queued forever |
| onDownloadChanged | `(manager, download, finalException: Exception?)` — not a progress delta |
| DownloadIndex.getDownloads | takes ONE `@Download.State Int` (NOT IntArray); returns DownloadCursor — iterate + `.use {}` it. (Array overload is newer) |
| DownloadIndex.getDownloads() future | NOT a future. Cursor. |
| MediaItem.setCustomCacheKey | EXISTS but is `@UnstableApi` — file needs `@OptIn(UnstableApi::class)` |
| DataSpec key field | named `key` (not customCacheKey) |
| String building | `"${profile.baseUrl}/rest/stream.view?id=$songId&format=raw&${authParams(profile)}"` |

## Conventions

- **Version headers**: every file starts `// Filename.kt — vX.Y.Z` + changelog comment per version
- **Full-file replacements preferred** for code delivery to the maintainer (he's a beginner; surgical patches caused broken builds historically). Direct edits (agent tools) work now, but keep each edit small and explained
- **Version catalog**: `gradle/libs.versions.toml` owns ALL plugin versions (KSP `2.1.0-1.0.29` must match Kotlin 2.1.0; plugin alias in app build). NEVER put a plugin version block in `settings.gradle.kts` — it shadows the catalog (this caused a 3-run failure loop)
- **CI**: GitHub Actions `.github/workflows/nightly.yml` — builds `assembleRelease --no-daemon` on every push to main, publishes signed APK to a GitHub **Release** tagged `nightly-r<run_number>` (unique tags; Obtainium needs genuinely-new release identity), prunes to 3 newest (keep rollback buffer), versionCode = `GITHUB_RUN_NUMBER + 3`, versionName `0.2.0-r<N>` (gradle reads env). `contents: write` permission needed on the job. Signing secrets: KEYSTORE_BASE64, KEYSTORE_PASSWORD, alias `flamecast`
- **Obtainium** on the phone watches GitHub Releases of the repo — installs each new nightly automatically. (Old "nightly" rolling tag broke Obtainium detection — do not revert to a fixed tag)
- **Python/awk parsing traps in CI**: `gh release list --json tagName --jq '.[].tagName'` — never parse the default tab output
- **KSP/Kotlin**: versions must match; Room 2.6.1; Compose BOM via kotlin.compose plugin
- UI text in English; slang welcome in comments
- Maintainer's phone is the test device; no unit/instrumented tests — manual gauntlets

## Build/test workflow

Maintainer: macOS, builds via CI push to GitHub, phone gets builds via Obtainium (GitHub releases source).
Test gauntlet for offline features: airplane-mode (Tailscale off), force-close, cold boot, offline play, reconnect flush.

## Roadmap status

**v0.2.0 — SHIPPED (offline complete):**
- ✅ Offline metadata (Room notebook: artists/albums/songs/bios), instant offline open
- ✅ Offline covers (stable auth + Coil cache + vault prefetch + album-level cover URL for NowPlaying)
- ✅ Offline artist pages (derived) + bios
- ✅ Playback cache (LRU, configurable 1/2/5/10 GB in Settings)
- ✅ **Explicit downloads (VAULT)** — square icon button (cloud → x/y → floppy disk), 40dp, beside PLAY (PLAY stretches). Album-level. DownloadManager + shared PlaybackCache. Offline playback verified on device (Tailscale off, force-kill, cold boot)
- ✅ **Offline scrobble queue** — Room `scrobble_queue` + flush on reconnect (init + post-loadLibrary)
- ✅ Settings: servers (top) + cache size (bottom), flat — no sub-grouping (maintainer preference)
- ✅ Sort persistence (AppSettings artist_sort, default TOTAL_PLAYS)
- ✅ Nightly CI → Obtainium auto-updates
- ✅ Track rows: zero-padded `01` numbers, `4★` rating, `40×` play count, `m:ss` duration
- ✅ Multi-disc album blocks (Disc N headers, tap = collapse, double-tap = play disc)

**v0.3 candidates (not yet chosen):**
- Local search against Room data (search currently server-only)
- Playlists support
- Cache usage display in Settings ("x of y GB used")
- Queue management UI
- Album wall sorting (play count / recent)
- Per-song download buttons
- Phase-2 downloads: foreground DownloadService with notification (survives app death)

**Known accepted limitations:**
- Album pages never opened before show empty tracklist offline (until vaulted)
- DB migrations destructive (version bump = wipe + resync online)
- Downloads run only while app alive (phase 1)
- `playQueue` guards `?: return` if no active profile; a null profile string `"nullnull/..."` crash was seen once in logs — unresolved root cause, watch for recurrence

## Past debugging history (so it doesn't repeat)

- KSP version must match Kotlin; plugin version ONLY in libs.versions.toml + alias in app build file (stale block in settings.gradle.kts shadowed it)
- `abstract fun libraryDao(): LibraryDao()` — no parens on return type (typo → "Expecting member declaration" col 42-43)
- `onDismissRequest` — capital D (typo survived two pushes)
- `media3-exoplayer-offline` is a phantom artifact — don't add it
- DownloadManager executor empty lambda → downloads never run ("0/12 forever")
- `downloadIndex.getDownloads()` = cursor not future; 1.5.1 takes single state Int
- Album `userRating` is INT (0-5) — Navidrome has no half stars (whole integers only in Subsonic API)
- Subsonic: `song.parent` = album id; song-level coverArt differs from album-level coverArt
- room DB versions: v1 library → v2 songs+bios → v3 userRating+playCount on songs → v4 scrobble_queue
- `.DS_Store` in commits → .gitignore added (.gitignore guards *.jks too); macOS: `defaults write com.apple.desktopservices DSDontWriteNetworkStores true`
- git push HTTPS needs PAT (password auth dead); SSH key alternative set up on first machine

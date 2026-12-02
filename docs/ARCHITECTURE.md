# VistaX Architecture Overview

## 1. System Topology

VistaX is an independent ITVX-inspired mobile streaming demonstration pairing a **Jetpack Compose + Media3 Android client** with a **FastAPI + PostgreSQL + S3/MinIO + FFmpeg backend**.

- **Android Client (`/app`)**: Clean MVVM architecture separating UI (`ui/screens`, `ui/components`, `ui/theme`), state (`ui/viewmodel/VistaXViewModel.kt`), playback ownership (`player/PlaybackController.kt`), typed API + local persistence (`data/api`, `data/local`, `data/repository`), and domain DTOs (`data/model`).
- **Python Backend (`/backend`)**: FastAPI REST service (`app/main.py`), SQLAlchemy 2 ORM models (`app/models.py`), Alembic migrations (`alembic/`), authorization & progress conflict services (`app/services/`), S3/local media adapter (`app/storage.py`), and FFmpeg/ffprobe HLS packaging pipeline (`app/media_pipeline.py`).
- **Media Provenance (`/backend/media_fixtures`)**: All playable streams are generated locally via `generate_fixtures.py` using FFmpeg synthetic test bars, tones, timecode burn-in, multi-rendition HLS (`720p`, `480p`, `360p`), and WebVTT captions (`PROVENANCE.md`). Identical fixtures are bundled into `app/src/main/assets/media/` so the APK plays real adaptive HLS streams even when offline or running in a standalone emulator.

---

## 2. Android Player Ownership & Lifecycle Model

To eliminate duplicate `ExoPlayer` instances across Compose recompositions and configuration changes:
1. **Single Owner (`VistaXApplication`)**: `PlaybackController` is lazily instantiated once at the application level (`app.playbackController`) rather than inside a Composable `remember` block.
2. **Lifecycle & Audio Focus**:
   - `ExoPlayer` is configured with `AudioAttributes` (`C.USAGE_MEDIA`, `C.AUDIO_CONTENT_TYPE_MOVIE`, `handleAudioFocus = true`) and `setHandleAudioBecomingNoisy(true)` for headphone disconnection.
   - `PlayerScreen` attaches a `LifecycleEventObserver` to pause playback on `ON_STOP` and flush watch progress.
   - Process restoration uses `rememberSaveable` (`wasRestoredFromProcess`) so restored playback preserves position without automatically starting audible output.
3. **Controls & Track Selection**:
   - `DefaultTrackSelector` manages adaptive ABR (`QualityCap.AUTO`) and manual caps (`720p`, `480p`, `360p`), WebVTT subtitle toggling (`C.TRACK_TYPE_TEXT`), and audio track language selection.
   - `Cast`, `Downloads`, and `Picture-in-Picture` remain explicitly disabled/unavailable until backed by real integrations.

---

## 3. Data Persistence, Caching & Token Security

- **Room Bounded Cache (`VistaXDatabase`)**:
  - `cached_programmes` (pruned to 50 entries) and `cached_channels` enable offline browsing.
  - `cached_watchlist` tracks per-profile items and optimistic `pendingAction` flags, rolling back automatically on 4xx server rejections.
  - `stored_progress` and `pending_progress_queue` (bounded to 100 queued items) capture offline playback checkpoints and flush automatically when connectivity returns.
- **DataStore Preferences (`PreferencesStore`)**: Persists active profile ID, default captions toggle, reduced motion, offline simulation toggle, configurable wordmark prefix, and schedule timezone.
- **Keystore Token Storage (`KeystoreTokenStore`)**: Generates a non-exportable `AES-256-GCM` key in `AndroidKeyStore` to encrypt bearer access tokens with a random 12-byte IV prior to writing to DataStore (with an in-memory fallback strictly for JVM Robolectric test environments).

---

## 4. Media Pipeline Stages

Implemented in `backend/app/media_pipeline.py`:
`upload -> inspect (ffprobe) -> validate -> transcode (720p/480p/360p) -> package (HLS + master.m3u8) -> verify -> publish-ready`
Live channels wrap VOD segments into a deterministic UTC-clock sliding-window `#EXT-X-MEDIA-SEQUENCE` playlist so channels stay continuous without looping from zero on reconnect.

# Build, Backend Deployment & Testing Guide

## 1. Local Backend Deployment (Docker Compose)

Start PostgreSQL 16, MinIO (S3-compatible storage), and the FastAPI API server from the workspace root:

```bash
docker compose up --build
```

The API listens on `http://localhost:8000` (reached by Android Emulator at `http://10.0.2.2:8000/`).

### Database Migrations (Alembic)

```bash
cd backend
alembic upgrade head
```

### Regenerating Authorised HLS Media Fixtures

Requires Python 3.11+ and `ffmpeg` / `ffprobe`:

```bash
python3 backend/media_fixtures/generate_fixtures.py
```

This creates multi-rendition (`720p`, `480p`, `360p`) HLS playlists, `.ts` segments, and `.vtt` subtitles in both `backend/media_fixtures/hls/` and `app/src/main/assets/media/`.

---

## 2. Running Backend Tests (`pytest`)

Run the FastAPI integration suite (catalogues, Kids profile isolation, HMAC playback authorization, progress conflict resolution, idempotent subscription sandbox, and continuous live HLS windows) inside the API container or a local Python venv with `requirements.txt` installed:

```bash
docker compose run --rm api pytest -q backend/tests/test_api.py
```

---

## 3. Building & Testing the Android App

- **Build APK**:
  ```bash
  gradle :app:assembleDebug
  ```
- **Run Unit & Robolectric CUJ Tests**:
  ```bash
  gradle :app:testDebugUnitTest
  ```
- **Target API URL**: Configured in `app/build.gradle.kts` (`BuildConfig.API_BASE_URL = "http://10.0.2.2:8000/"`). Cleartext traffic is restricted by `app/src/main/res/xml/network_security_config.xml` strictly to local emulator/loopback hosts (`10.0.2.2`, `127.0.0.1`, `localhost`).
- **Demo Account Credentials**: `nadia@vistax.demo` / `vistax-demo-pass` (recovery sandbox code: `123456`).
- **Offline / Standalone Mode**: Toggle *Simulate Offline Mode* inside **Profile & Settings** (or run without Docker active) to exercise Room caching, optimistic watchlists, queued progress synchronization, and bundled Media3 HLS playback seamlessly.

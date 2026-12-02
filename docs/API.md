# VistaX Streaming Platform API Contract

Base path: `/api/v1`  
Independent design concept demonstration API powered by Python FastAPI, PostgreSQL, and S3-compatible object storage (MinIO).

---

## 1. Health & Brand Configuration

### `GET /api/v1/health`
Returns service readiness status.
- **200 OK**: `{"status": "ok", "service": "vistax-api", "version": "1.0.0"}`

### `GET /api/v1/config`
Returns configurable branding tokens so the client never hardcodes brand copy or theme metadata.
- **200 OK**:
```json
{
  "wordmark_prefix": "vista",
  "wordmark_suffix": "X",
  "accent_hex": "#DFFF24",
  "concept_notice": "Independent design concept · Illustrative programmes"
}
```

---

## 2. Authentication & Profile Isolation

### `POST /api/v1/auth/signin`
Authenticates an account using `scrypt` password verification and issues a signed HS256 JWT bearer token.
- **Request**: `{"email": "nadia@vistax.demo", "password": "vistax-demo-pass"}`
- **200 OK**: `AuthResponse` (`access_token`, `token_type`, `account_id`, `email`, `territory`, `profiles[]`)
- **401 Unauthorized**: Invalid email or password.

### `POST /api/v1/auth/recover` & `POST /api/v1/auth/recover/confirm`
Sandbox password recovery flow (demo recovery code `123456`).

### `GET /api/v1/profiles`
Lists isolated profiles (`p1` Nadia, `p2` Callum, `p3` Family Lounge [Kids]) for the authenticated account.

### `PATCH /api/v1/profiles/{profile_id}/preferences`
Updates `personalization_enabled`, `timezone_id`, and `preferred_genres` per profile. Enforces account ownership when authenticated (`403 Forbidden` on cross-account access).

---

## 3. Catalogue, Recommendations & Search

### `GET /api/v1/programmes?profile_id=&genre=&collection=`
Lists published programmes with separated Seasons, Episodes, Renditions, Captions, Audio Tracks, Artwork Keys, and Availability Rules.
- Automatically excludes programmes where `is_kids_eligible == false` when `profile.is_kids == true`.

### `GET /api/v1/programmes/{programme_id}`
Returns full detail payload for a published programme.

### `GET /api/v1/recommendations/{profile_id}`
Returns ordered recommendations using profile genre preferences and viewing history when `personalization_enabled == true`, or neutral editorial ordering when disabled.

### `GET /api/v1/search?q=&genre=&profile_id=`
Full-text filtering across programme titles, genres, synopses, and episode metadata while respecting Kids profile eligibility.

---

## 4. Playback Authorisation & Signed Media Delivery

### `POST /api/v1/playback/authorize`
Server-side entitlement, availability, and Kids-profile check before issuing time-limited HMAC-signed HLS URLs.
- **Request**: `{"profile_id": "p1", "target_type": "episode", "target_id": "after_the_rain_s1e1", "territory": "GB"}`
- **Checks**:
  1. Profile exists (and matches bearer account if supplied).
  2. Kids profile gate (`403 Forbidden` if `!is_kids_eligible`).
  3. Publication & availability window / territory rules (`403 Forbidden` on expired/restricted content).
  4. Subscription tier (`402 Payment Required` if `requires_premium` and account is on Free tier).
  5. Verified asset readiness (`409 Conflict` if transcode/verify pipeline has not completed).
- **200 OK**: `PlaybackSessionOut` containing `session_id`, HMAC-signed `stream_url`, `captions_url`, `expires_at`, `actual_duration_seconds`, `provenance_label`, and non-commercial `ad_cue_label` on Free tier.

### `GET /api/v1/media/signed/{session_id}/{asset_id}/{subpath}`
Validates HMAC signature, expiration timestamp, session revocation, and asset binding (`401`/`403` when expired or tampered), then serves rewritten HLS playlists (`.m3u8`), WebVTT captions (`.vtt`), or MPEG-TS segments (`.ts`) from S3/MinIO or local fixture storage. Live channels return a UTC sliding-window HLS manifest (`build_continuous_live_playlist`).

---

## 5. Watchlists & Progress Conflict Policy

### `GET /api/v1/watchlist/{profile_id}` · `POST /api/v1/watchlist` · `DELETE /api/v1/watchlist/{profile_id}/{programme_id}`
Per-profile saved list. Duplicate `POST` requests are idempotent.

### `GET /api/v1/progress/{profile_id}` · `POST /api/v1/progress` · `DELETE /api/v1/progress/{profile_id}`
Tracks playback progress per `(profile_id, episode_id)` with an explicit **conflict-resolution policy**:
- **Never blindly take `max(position)`**: an `is_intentional_restart: true` update resets `position_seconds` cleanly back to `0` while keeping `accumulated_watch_seconds` separate and monotonic.
- **Same-session ordering**: updates with `update_sequence <= stored.update_sequence` for the same `playback_session_id` are rejected (`accepted: false`, `conflict_resolution: "rejected_stale_sequence"`).
- **Cross-device ordering**: updates from a different session use `observed_at` timestamp precedence.

---

## 6. Live Channels & Subscription Sandbox

### `GET /api/v1/channels`
Returns `vx1`–`vx4` (`Demo live`) channels with UTC `BroadcastSchedule` slots, channel health state, and `catchup_window_seconds` (`vx3` supports restart).

### `GET /api/v1/subscriptions/{account_id}` · `POST /api/v1/subscriptions/sandbox-event`
Idempotent subscription sandbox (`provider_event_id` deduplication) switching between `plan_free` (ad-supported) and `plan_premium` (ad-free + unlocks premium episodes).

from __future__ import annotations

import os
import sys
from datetime import datetime, timedelta, timezone
from pathlib import Path

import pytest
from fastapi.testclient import TestClient

BACKEND_DIR = Path(__file__).resolve().parents[1]
if str(BACKEND_DIR) not in sys.path:
    sys.path.insert(0, str(BACKEND_DIR))

os.environ["DATABASE_URL"] = f"sqlite:///{BACKEND_DIR / 'test_vistax.db'}"
os.environ["JWT_SECRET"] = "test-jwt-secret-key-for-pytest-only-32chars"
os.environ["SIGNING_SECRET"] = "test-signing-secret-key-for-pytest-only"

from app.main import app  # noqa: E402
from app.database import Base, engine, SessionLocal  # noqa: E402
from app.models import PlaybackSession  # noqa: E402
from app.seed import seed_database  # noqa: E402


@pytest.fixture(autouse=True)
def reset_db():
    Base.metadata.drop_all(bind=engine)
    Base.metadata.create_all(bind=engine)
    with SessionLocal() as db:
        seed_database(db)
    yield
    Base.metadata.drop_all(bind=engine)


@pytest.fixture()
def client():
    with TestClient(app) as c:
        yield c


def test_seeded_catalogue_has_10_programmes_and_after_the_rain(client: TestClient):
    res = client.get("/api/v1/programmes")
    assert res.status_code == 200
    progs = res.json()
    assert len(progs) >= 10
    titles = {p["title"] for p in progs}
    for required in ["After the Rain", "The Harbour", "Flatmates", "A Taste of Home", "Wild After Dark"]:
        assert required in titles


def test_auth_signin_recovery_and_profile_isolation(client: TestClient):
    bad = client.post("/api/v1/auth/signin", json={"email": "nadia@vistax.demo", "password": "wrong"})
    assert bad.status_code == 401

    ok = client.post("/api/v1/auth/signin", json={"email": "nadia@vistax.demo", "password": "vistax-demo-pass"})
    assert ok.status_code == 200
    token = ok.json()["access_token"]
    headers = {"Authorization": f"Bearer {token}"}

    # Nadia (p1) vs Callum (p2) watchlist & history isolation
    w1 = client.get("/api/v1/watchlist/p1", headers=headers).json()
    w2 = client.get("/api/v1/watchlist/p2", headers=headers).json()
    assert {p["id"] for p in w1} != {p["id"] for p in w2}

    p1_prog = client.get("/api/v1/progress/p1").json()
    p2_prog = client.get("/api/v1/progress/p2").json()
    assert len(p1_prog) >= 1
    assert len(p2_prog) == 0

    # Kids profile filtering
    kids_progs = client.get("/api/v1/programmes?profile_id=p3").json()
    assert all(p["is_kids_eligible"] for p in kids_progs)

    # Account recovery flow
    client.post("/api/v1/auth/recover", json={"email": "nadia@vistax.demo"})
    confirm = client.post(
        "/api/v1/auth/recover/confirm",
        json={"email": "nadia@vistax.demo", "recovery_code": "123456", "new_password": "new-secure-password"},
    )
    assert confirm.status_code == 200


def test_playback_authorization_signed_media_and_expired_session(client: TestClient):
    # Unavailable episode rejected
    unavail = client.post(
        "/api/v1/playback/authorize",
        json={"profile_id": "p1", "target_type": "episode", "target_id": "after_the_rain_s1e4"},
    )
    assert unavail.status_code == 403

    # Premium-gated episode rejected on free plan
    prem = client.post(
        "/api/v1/playback/authorize",
        json={"profile_id": "p1", "target_type": "episode", "target_id": "after_the_rain_s1e5"},
    )
    assert prem.status_code == 402

    # Valid episode returns signed URLs that serve real HLS & WebVTT
    auth = client.post(
        "/api/v1/playback/authorize",
        json={"profile_id": "p1", "target_type": "episode", "target_id": "after_the_rain_s1e1"},
    )
    assert auth.status_code == 200
    data = auth.json()
    assert "token=" in data["stream_url"]

    master = client.get(data["stream_url"].replace("http://testserver", ""))
    assert master.status_code == 200
    assert "#EXT-X-STREAM-INF" in master.text

    vtt = client.get(data["captions_url"].replace("http://testserver", ""))
    assert vtt.status_code == 200
    assert "WEBVTT" in vtt.text

    # Tampered signature rejected
    bad_sig = data["stream_url"].replace("http://testserver", "") + "tampered"
    assert client.get(bad_sig).status_code == 403

    # Expired session rejected
    with SessionLocal() as db:
        ps = db.get(PlaybackSession, data["session_id"])
        ps.expires_at = datetime.now(timezone.utc) - timedelta(minutes=1)
        db.commit()
    assert client.get(data["stream_url"].replace("http://testserver", "")).status_code == 401


def test_progress_conflict_policy_order_and_intentional_restart(client: TestClient):
    t0 = datetime(2026, 12, 1, 20, 0, 0, tzinfo=timezone.utc)
    # Sequence 2 arrives
    r1 = client.post(
        "/api/v1/progress",
        json={
            "profile_id": "p2",
            "episode_id": "after_the_rain_s1e1",
            "playback_session_id": "sess_a",
            "position_seconds": 15.0,
            "duration_seconds": 24.0,
            "watch_delta_seconds": 15.0,
            "update_sequence": 2,
            "observed_at": t0.isoformat(),
        },
    )
    assert r1.status_code == 200
    assert r1.json()["accepted"] is True

    # Out-of-order stale sequence 1 rejected
    r2 = client.post(
        "/api/v1/progress",
        json={
            "profile_id": "p2",
            "episode_id": "after_the_rain_s1e1",
            "playback_session_id": "sess_a",
            "position_seconds": 5.0,
            "duration_seconds": 24.0,
            "watch_delta_seconds": 5.0,
            "update_sequence": 1,
            "observed_at": (t0 + timedelta(seconds=5)).isoformat(),
        },
    )
    assert r2.status_code == 200
    assert r2.json()["accepted"] is False
    assert r2.json()["position_seconds"] == 15.0

    # Intentional restart lowers position while preserving accumulated watch time
    r3 = client.post(
        "/api/v1/progress",
        json={
            "profile_id": "p2",
            "episode_id": "after_the_rain_s1e1",
            "playback_session_id": "sess_b",
            "position_seconds": 1.0,
            "duration_seconds": 24.0,
            "watch_delta_seconds": 1.0,
            "update_sequence": 1,
            "observed_at": (t0 + timedelta(minutes=1)).isoformat(),
            "completion_state": "restarted",
            "is_intentional_restart": True,
        },
    )
    assert r3.status_code == 200
    assert r3.json()["accepted"] is True
    assert r3.json()["position_seconds"] == 1.0
    assert r3.json()["accumulated_watch_seconds"] == 16.0


def test_live_channel_continuous_hls_and_idempotent_watchlist_and_billing(client: TestClient):
    channels = client.get("/api/v1/channels").json()
    assert len(channels) == 4
    assert all(c["badge"] == "Demo live" for c in channels)

    live_auth = client.post(
        "/api/v1/playback/authorize",
        json={"profile_id": "p1", "target_type": "channel", "target_id": "vx1"},
    )
    assert live_auth.status_code == 200
    live_url = live_auth.json()["stream_url"].replace("http://testserver", "")
    variant_url = live_url.replace("master.m3u8", "480p/playlist.m3u8")
    live_playlist = client.get(variant_url)
    assert live_playlist.status_code == 200
    assert "#EXT-X-PROGRAM-DATE-TIME:" in live_playlist.text
    assert "#EXT-X-ENDLIST" not in live_playlist.text

    # Idempotent watchlist add/remove
    client.post("/api/v1/watchlist", json={"profile_id": "p2", "programme_id": "after_the_rain"})
    client.post("/api/v1/watchlist", json={"profile_id": "p2", "programme_id": "after_the_rain"})
    wl = client.get("/api/v1/watchlist/p2").json()
    assert [p["id"] for p in wl].count("after_the_rain") == 1

    # Idempotent subscription sandbox event unlocks premium episode
    ev = {"account_id": "acc_demo", "plan_id": "plan_premium", "provider_event_id": "evt_101"}
    sub1 = client.post("/api/v1/subscriptions/sandbox-event", json=ev)
    sub2 = client.post("/api/v1/subscriptions/sandbox-event", json=ev)
    assert sub1.status_code == 200 and sub2.status_code == 200
    assert sub2.json()["tier"] == "premium"

    prem_ok = client.post(
        "/api/v1/playback/authorize",
        json={"profile_id": "p1", "target_type": "episode", "target_id": "after_the_rain_s1e5"},
    )
    assert prem_ok.status_code == 200

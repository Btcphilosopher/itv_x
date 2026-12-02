from __future__ import annotations

from contextlib import asynccontextmanager
from datetime import datetime, timezone
from typing import Optional

from fastapi import Depends, FastAPI, Header, HTTPException, Query, Request, Response
from fastapi.middleware.cors import CORSMiddleware
from sqlalchemy import delete, select
from sqlalchemy.orm import Session

from .config import settings
from .database import Base, SessionLocal, engine, get_db
from .media_pipeline import build_continuous_live_playlist
from .models import (
    Account,
    ArtworkAsset,
    AudioTrack,
    AvailabilityRule,
    BrandConfig,
    BroadcastSchedule,
    CaptionTrack,
    Channel,
    Episode,
    PaymentEvent,
    PlaybackSession,
    Season,
    Series,
    SourceAsset,
    StreamingRendition,
    SubscriptionPlan,
    UserProfile,
    UserSubscription,
    WatchProgress,
    WatchlistItem,
)
from .schemas import (
    AuthResponse,
    AudioTrackOut,
    BrandConfigOut,
    CaptionTrackOut,
    ChannelOut,
    EpisodeOut,
    PlaybackAuthorizeRequest,
    PlaybackSessionOut,
    ProfileOut,
    ProfilePreferencesPatch,
    ProgrammeOut,
    ProgressOut,
    ProgressUpsertRequest,
    RecoverConfirmRequest,
    RecoverRequest,
    RenditionOut,
    ScheduleSlotOut,
    SearchResponse,
    SeasonOut,
    SignInRequest,
    SubscriptionOut,
    SubscriptionSimulateRequest,
    WatchlistToggleRequest,
)
from .security import (
    hash_password,
    issue_access_token,
    verify_access_token,
    verify_media_token,
    verify_password,
)
from .seed import seed_database
from .services.playback_service import authorize_playback
from .services.progress_service import upsert_progress
from .storage import media_storage


@asynccontextmanager
async def lifespan(_: FastAPI):
    Base.metadata.create_all(bind=engine)
    with SessionLocal() as db:
        seed_database(db)
    yield


app = FastAPI(title="VistaX Streaming Platform API", version="1.0.0", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["GET", "POST", "PUT", "PATCH", "DELETE"],
    allow_headers=["*"],
)


def _optional_account_id(authorization: Optional[str] = Header(default=None)) -> Optional[str]:
    if not authorization or not authorization.lower().startswith("bearer "):
        return None
    token = authorization.split(" ", 1)[1].strip()
    payload = verify_access_token(token)
    if not payload:
        raise HTTPException(status_code=401, detail="Invalid or expired access token")
    return str(payload["sub"])


def _require_account_id(authorization: Optional[str] = Header(default=None)) -> str:
    acc_id = _optional_account_id(authorization)
    if not acc_id:
        raise HTTPException(status_code=401, detail="Authentication required")
    return acc_id


def _profile_to_out(p: UserProfile) -> ProfileOut:
    return ProfileOut(
        id=p.id,
        account_id=p.account_id,
        name=p.name,
        is_kids=p.is_kids,
        avatar_color=p.avatar_color,
        preferred_genres=[g.strip() for g in p.preferred_genres.split(",") if g.strip()],
        personalization_enabled=p.personalization_enabled,
        timezone_id=p.timezone_id,
    )


def _build_episode_out(db: Session, ep: Episode, series_art_key: str) -> EpisodeOut:
    rule = db.execute(
        select(AvailabilityRule).where(
            AvailabilityRule.target_type == "episode",
            AvailabilityRule.target_id == ep.id,
        )
    ).scalar_one_or_none()
    is_avail = ep.publish_state == "published" and (rule.is_available if rule else True)
    unavail_reason = rule.unavailable_reason if (rule and not is_avail) else (
        "Not yet published" if ep.publish_state != "published" else None
    )
    requires_prem = rule.requires_premium if rule else False

    asset = db.get(SourceAsset, ep.source_asset_id) if ep.source_asset_id else None
    renditions = (
        db.execute(select(StreamingRendition).where(StreamingRendition.source_asset_id == asset.id)).scalars().all()
        if asset else []
    )
    captions = (
        db.execute(select(CaptionTrack).where(CaptionTrack.source_asset_id == asset.id)).scalars().all()
        if asset else []
    )
    audios = (
        db.execute(select(AudioTrack).where(AudioTrack.source_asset_id == asset.id)).scalars().all()
        if asset else []
    )
    season = db.get(Season, ep.season_id)
    thumb = "img_manchester_viaduct" if ep.episode_number == 2 else series_art_key

    return EpisodeOut(
        id=ep.id,
        series_id=ep.series_id,
        season_number=season.season_number if season else 1,
        episode_number=ep.episode_number,
        title=ep.title,
        synopsis=ep.synopsis,
        editorial_duration_minutes=ep.editorial_duration_minutes,
        actual_duration_seconds=ep.actual_duration_seconds,
        intro_start_seconds=ep.intro_start_seconds,
        intro_end_seconds=ep.intro_end_seconds,
        thumbnail_key=thumb,
        is_available=is_avail,
        unavailable_reason=unavail_reason,
        requires_premium=requires_prem,
        is_test_footage=asset.is_test_footage if asset else True,
        provenance_label=asset.provenance_label if asset else "Pending media ingest",
        renditions=[RenditionOut(label=r.label, width=r.width, height=r.height, bitrate_bps=r.bitrate_bps) for r in renditions],
        captions=[CaptionTrackOut(language=c.language, label=c.label, format=c.format) for c in captions],
        audio_tracks=[AudioTrackOut(language=a.language, label=a.label, channels=a.channels, codec=a.codec) for a in audios],
    )


def _build_programme_out(db: Session, series: Series) -> ProgrammeOut:
    art = db.execute(
        select(ArtworkAsset).where(ArtworkAsset.entity_type == "series", ArtworkAsset.entity_id == series.id)
    ).scalar_one_or_none()
    art_key = art.resource_key if art else "img_after_the_rain"

    seasons = db.execute(
        select(Season).where(Season.series_id == series.id).order_by(Season.season_number)
    ).scalars().all()

    seasons_out: list[SeasonOut] = []
    flat_eps: list[EpisodeOut] = []
    for s in seasons:
        eps = db.execute(
            select(Episode).where(Episode.season_id == s.id).order_by(Episode.episode_number)
        ).scalars().all()
        ep_outs = [_build_episode_out(db, ep, art_key) for ep in eps]
        seasons_out.append(SeasonOut(id=s.id, season_number=s.season_number, title=s.title, episodes=ep_outs))
        flat_eps.extend(ep_outs)

    rule = db.execute(
        select(AvailabilityRule).where(AvailabilityRule.target_type == "series", AvailabilityRule.target_id == series.id)
    ).scalar_one_or_none()

    return ProgrammeOut(
        id=series.id,
        title=series.title,
        tagline=series.tagline,
        synopsis=series.synopsis,
        genre=series.genre,
        badge=series.badge,
        collections=[c.strip() for c in series.collections_csv.split(",") if c.strip()],
        is_kids_eligible=series.is_kids_eligible,
        is_featured=series.is_featured,
        total_episodes=series.total_episodes,
        hero_image_key=art_key,
        is_available=rule.is_available if rule else True,
        unavailable_reason=rule.unavailable_reason if rule else None,
        seasons=seasons_out,
        episodes=flat_eps,
    )


@app.get("/api/v1/health")
def health() -> dict:
    return {"status": "ok", "service": "vistax-api", "version": "1.0.0"}


@app.get("/api/v1/config", response_model=BrandConfigOut)
def get_brand_config(db: Session = Depends(get_db)) -> BrandConfigOut:
    cfg = db.get(BrandConfig, 1)
    if not cfg:
        return BrandConfigOut(
            wordmark_prefix=settings.brand_prefix,
            wordmark_suffix=settings.brand_suffix,
            accent_hex="#DFFF24",
            concept_notice=settings.brand_notice,
        )
    return BrandConfigOut(
        wordmark_prefix=cfg.wordmark_prefix,
        wordmark_suffix=cfg.wordmark_suffix,
        accent_hex=cfg.accent_hex,
        concept_notice=cfg.concept_notice,
    )


@app.post("/api/v1/auth/signin", response_model=AuthResponse)
def sign_in(req: SignInRequest, db: Session = Depends(get_db)) -> AuthResponse:
    acc = db.execute(select(Account).where(Account.email == req.email.strip().lower())).scalar_one_or_none()
    if not acc or not verify_password(req.password, acc.password_hash):
        raise HTTPException(status_code=401, detail="Invalid email or password")
    profiles = db.execute(select(UserProfile).where(UserProfile.account_id == acc.id)).scalars().all()
    token = issue_access_token(acc.id, acc.territory)
    return AuthResponse(
        access_token=token,
        account_id=acc.id,
        email=acc.email,
        territory=acc.territory,
        profiles=[_profile_to_out(p) for p in profiles],
    )


@app.post("/api/v1/auth/recover")
def request_recovery(req: RecoverRequest, db: Session = Depends(get_db)) -> dict:
    acc = db.execute(select(Account).where(Account.email == req.email.strip().lower())).scalar_one_or_none()
    if not acc:
        return {"status": "accepted", "message": "If the account exists, a recovery code has been prepared."}
    acc.recovery_code_hash = hash_password("123456")
    db.commit()
    return {
        "status": "accepted",
        "message": "Demo recovery code issued (sandbox code: 123456).",
    }


@app.post("/api/v1/auth/recover/confirm")
def confirm_recovery(req: RecoverConfirmRequest, db: Session = Depends(get_db)) -> dict:
    acc = db.execute(select(Account).where(Account.email == req.email.strip().lower())).scalar_one_or_none()
    if not acc or not acc.recovery_code_hash or not verify_password(req.recovery_code, acc.recovery_code_hash):
        raise HTTPException(status_code=400, detail="Invalid recovery code")
    acc.password_hash = hash_password(req.new_password)
    acc.recovery_code_hash = None
    db.commit()
    return {"status": "password_updated"}


@app.get("/api/v1/profiles", response_model=list[ProfileOut])
def list_profiles(
    account_id: Optional[str] = Depends(_optional_account_id),
    db: Session = Depends(get_db),
) -> list[ProfileOut]:
    target_acc = account_id or "acc_demo"
    rows = db.execute(select(UserProfile).where(UserProfile.account_id == target_acc)).scalars().all()
    return [_profile_to_out(p) for p in rows]


@app.patch("/api/v1/profiles/{profile_id}/preferences", response_model=ProfileOut)
def update_profile_preferences(
    profile_id: str,
    patch: ProfilePreferencesPatch,
    account_id: Optional[str] = Depends(_optional_account_id),
    db: Session = Depends(get_db),
) -> ProfileOut:
    p = db.get(UserProfile, profile_id)
    if not p:
        raise HTTPException(status_code=404, detail="Profile not found")
    if account_id and p.account_id != account_id:
        raise HTTPException(status_code=403, detail="Forbidden profile access")
    if patch.personalization_enabled is not None:
        p.personalization_enabled = patch.personalization_enabled
    if patch.timezone_id is not None:
        p.timezone_id = patch.timezone_id
    if patch.preferred_genres is not None:
        p.preferred_genres = ",".join(patch.preferred_genres)
    db.commit()
    db.refresh(p)
    return _profile_to_out(p)


@app.get("/api/v1/programmes", response_model=list[ProgrammeOut])
def list_programmes(
    profile_id: Optional[str] = Query(default=None),
    genre: Optional[str] = Query(default=None),
    collection: Optional[str] = Query(default=None),
    db: Session = Depends(get_db),
) -> list[ProgrammeOut]:
    profile = db.get(UserProfile, profile_id) if profile_id else None
    stmt = select(Series).where(Series.publish_state == "published").order_by(Series.featured_rank)
    rows = db.execute(stmt).scalars().all()

    filtered = []
    for s in rows:
        if profile and profile.is_kids and not s.is_kids_eligible:
            continue
        if genre and genre.lower() != "all" and s.genre.lower() != genre.lower():
            continue
        if collection and collection.lower() not in s.collections_csv.lower():
            continue
        filtered.append(_build_programme_out(db, s))
    return filtered


@app.get("/api/v1/programmes/{programme_id}", response_model=ProgrammeOut)
def get_programme(programme_id: str, db: Session = Depends(get_db)) -> ProgrammeOut:
    s = db.get(Series, programme_id)
    if not s or s.publish_state != "published":
        raise HTTPException(status_code=404, detail="Programme not found")
    return _build_programme_out(db, s)


@app.get("/api/v1/recommendations/{profile_id}", response_model=list[ProgrammeOut])
def get_recommendations(profile_id: str, db: Session = Depends(get_db)) -> list[ProgrammeOut]:
    profile = db.get(UserProfile, profile_id)
    if not profile:
        raise HTTPException(status_code=404, detail="Profile not found")
    rows = db.execute(select(Series).where(Series.publish_state == "published")).scalars().all()
    eligible = [s for s in rows if not (profile.is_kids and not s.is_kids_eligible)]

    if not profile.personalization_enabled:
        eligible.sort(key=lambda s: s.featured_rank)
        return [_build_programme_out(db, s) for s in eligible]

    interests = {g.strip().lower() for g in profile.preferred_genres.split(",") if g.strip()}
    history_rows = db.execute(select(WatchProgress).where(WatchProgress.profile_id == profile_id)).scalars().all()
    watched_series_ids = set()
    for h in history_rows:
        ep = db.get(Episode, h.episode_id)
        if ep:
            watched_series_ids.add(ep.series_id)

    def score(s: Series) -> tuple[int, int]:
        pts = 0
        if s.genre.lower() in interests:
            pts += 20
        if s.id in watched_series_ids:
            pts += 5
        if "Recently Added" in s.collections_csv:
            pts += 8
        return (-pts, s.featured_rank)

    eligible.sort(key=score)
    return [_build_programme_out(db, s) for s in eligible]


@app.get("/api/v1/search", response_model=SearchResponse)
def search_catalogue(
    q: str = Query(default=""),
    genre: Optional[str] = Query(default=None),
    profile_id: Optional[str] = Query(default=None),
    db: Session = Depends(get_db),
) -> SearchResponse:
    profile = db.get(UserProfile, profile_id) if profile_id else None
    needle = q.strip().lower()
    series_rows = db.execute(select(Series).where(Series.publish_state == "published")).scalars().all()

    prog_hits: list[ProgrammeOut] = []
    ep_hits: list[EpisodeOut] = []
    for s in series_rows:
        if profile and profile.is_kids and not s.is_kids_eligible:
            continue
        if genre and genre.lower() != "all" and s.genre.lower() != genre.lower():
            continue
        prog_out = _build_programme_out(db, s)
        matches_series = (
            not needle
            or needle in s.title.lower()
            or needle in s.genre.lower()
            or needle in s.synopsis.lower()
        )
        if matches_series:
            prog_hits.append(prog_out)
        for ep in prog_out.episodes:
            if needle and (needle in ep.title.lower() or needle in ep.synopsis.lower()):
                ep_hits.append(ep)

    return SearchResponse(query=q, genre=genre, programmes=prog_hits, episodes=ep_hits)


@app.post("/api/v1/playback/authorize", response_model=PlaybackSessionOut)
def authorize_playback_endpoint(
    req: PlaybackAuthorizeRequest,
    request: Request,
    account_id: Optional[str] = Depends(_optional_account_id),
    db: Session = Depends(get_db),
) -> PlaybackSessionOut:
    base_url = str(request.base_url).rstrip("/")
    return authorize_playback(db, req, base_url=base_url, account_id=account_id)


@app.get("/api/v1/media/signed/{session_id}/{asset_id}/{subpath:path}")
def serve_signed_media(
    session_id: str,
    asset_id: str,
    subpath: str,
    expires: int = Query(...),
    token: str = Query(...),
    request: Request = None,
    db: Session = Depends(get_db),
) -> Response:
    if not verify_media_token(session_id, asset_id, expires, token):
        raise HTTPException(status_code=403, detail="Media token invalid or expired")

    ps = db.get(PlaybackSession, session_id)
    if not ps or ps.revoked or ps.source_asset_id != asset_id:
        raise HTTPException(status_code=403, detail="Playback session invalid")

    exp = ps.expires_at
    if exp.tzinfo is None:
        exp = exp.replace(tzinfo=timezone.utc)
    if datetime.now(timezone.utc) > exp:
        raise HTTPException(status_code=401, detail="Playback session expired")

    asset = db.get(SourceAsset, asset_id)
    if not asset:
        raise HTTPException(status_code=404, detail="Asset not found")

    raw = media_storage.read_bytes(asset.s3_prefix, subpath)
    if raw is None:
        raise HTTPException(status_code=404, detail="Media object not found")

    if subpath.endswith(".m3u8"):
        text = raw.decode("utf-8")
        qs = f"expires={expires}&token={token}"
        if subpath == "master.m3u8":
            rewritten = []
            for ln in text.splitlines():
                if ln and not ln.startswith("#"):
                    rewritten.append(f"{ln}?{qs}")
                else:
                    rewritten.append(ln)
            content = "\n".join(rewritten) + "\n"
        elif asset.media_type == "live":
            variant_dir = subpath.rsplit("/", 1)[0]
            seg_base = f"{str(request.base_url).rstrip('/')}/api/v1/media/signed/{session_id}/{asset_id}/{variant_dir}"
            content = build_continuous_live_playlist(text, seg_base, qs)
        else:
            rewritten = []
            for ln in text.splitlines():
                if ln and not ln.startswith("#"):
                    rewritten.append(f"{ln}?{qs}")
                else:
                    rewritten.append(ln)
            content = "\n".join(rewritten) + "\n"
        return Response(content=content, media_type="application/vnd.apple.mpegurl")
    if subpath.endswith(".vtt"):
        return Response(content=raw, media_type="text/vtt")
    if subpath.endswith(".ts"):
        return Response(content=raw, media_type="video/mp2t")
    return Response(content=raw, media_type="application/octet-stream")


@app.get("/api/v1/progress/{profile_id}", response_model=list[ProgressOut])
def get_profile_progress(profile_id: str, db: Session = Depends(get_db)) -> list[ProgressOut]:
    rows = db.execute(
        select(WatchProgress).where(WatchProgress.profile_id == profile_id).order_by(WatchProgress.observed_at.desc())
    ).scalars().all()
    return [
        ProgressOut(
            profile_id=r.profile_id,
            episode_id=r.episode_id,
            playback_session_id=r.playback_session_id,
            position_seconds=r.position_seconds,
            duration_seconds=r.duration_seconds,
            accumulated_watch_seconds=r.accumulated_watch_seconds,
            update_sequence=r.update_sequence,
            observed_at=r.observed_at.replace(tzinfo=timezone.utc) if r.observed_at.tzinfo is None else r.observed_at,
            completion_state=r.completion_state,
            updated_at=r.updated_at.replace(tzinfo=timezone.utc) if r.updated_at.tzinfo is None else r.updated_at,
            accepted=True,
            conflict_resolution="stored",
        )
        for r in rows
    ]


@app.post("/api/v1/progress", response_model=ProgressOut)
def save_progress_endpoint(req: ProgressUpsertRequest, db: Session = Depends(get_db)) -> ProgressOut:
    if not db.get(UserProfile, req.profile_id):
        raise HTTPException(status_code=404, detail="Profile not found")
    return upsert_progress(db, req)


@app.delete("/api/v1/progress/{profile_id}")
def clear_profile_history(profile_id: str, db: Session = Depends(get_db)) -> dict:
    db.execute(delete(WatchProgress).where(WatchProgress.profile_id == profile_id))
    db.commit()
    return {"status": "history_cleared", "profile_id": profile_id}


@app.get("/api/v1/watchlist/{profile_id}", response_model=list[ProgrammeOut])
def get_watchlist(profile_id: str, db: Session = Depends(get_db)) -> list[ProgrammeOut]:
    items = db.execute(
        select(WatchlistItem).where(WatchlistItem.profile_id == profile_id).order_by(WatchlistItem.added_at.desc())
    ).scalars().all()
    results = []
    for item in items:
        s = db.get(Series, item.programme_id)
        if s:
            results.append(_build_programme_out(db, s))
    return results


@app.post("/api/v1/watchlist")
def add_watchlist_item(req: WatchlistToggleRequest, db: Session = Depends(get_db)) -> dict:
    if not db.get(UserProfile, req.profile_id) or not db.get(Series, req.programme_id):
        raise HTTPException(status_code=404, detail="Profile or programme not found")
    existing = db.execute(
        select(WatchlistItem).where(
            WatchlistItem.profile_id == req.profile_id,
            WatchlistItem.programme_id == req.programme_id,
        )
    ).scalar_one_or_none()
    if existing is None:
        db.add(WatchlistItem(profile_id=req.profile_id, programme_id=req.programme_id))
        db.commit()
    return {"status": "added", "programme_id": req.programme_id}


@app.delete("/api/v1/watchlist/{profile_id}/{programme_id}")
def remove_watchlist_item(profile_id: str, programme_id: str, db: Session = Depends(get_db)) -> dict:
    db.execute(
        delete(WatchlistItem).where(
            WatchlistItem.profile_id == profile_id,
            WatchlistItem.programme_id == programme_id,
        )
    )
    db.commit()
    return {"status": "removed", "programme_id": programme_id}


@app.get("/api/v1/channels", response_model=list[ChannelOut])
def list_channels(db: Session = Depends(get_db)) -> list[ChannelOut]:
    now = datetime.now(timezone.utc)
    channels = db.execute(select(Channel)).scalars().all()
    out: list[ChannelOut] = []
    for ch in channels:
        slots = db.execute(
            select(BroadcastSchedule).where(BroadcastSchedule.channel_id == ch.id).order_by(BroadcastSchedule.start_utc)
        ).scalars().all()
        slot_outs = []
        now_title = "Demo Live Feed"
        next_title = "Schedule Updating"
        for idx, sl in enumerate(slots):
            st = sl.start_utc.replace(tzinfo=timezone.utc) if sl.start_utc.tzinfo is None else sl.start_utc
            en = sl.end_utc.replace(tzinfo=timezone.utc) if sl.end_utc.tzinfo is None else sl.end_utc
            is_now = st <= now <= en or (idx == 0 and not any(
                (s2.start_utc.replace(tzinfo=timezone.utc) if s2.start_utc.tzinfo is None else s2.start_utc) <= now <=
                (s2.end_utc.replace(tzinfo=timezone.utc) if s2.end_utc.tzinfo is None else s2.end_utc)
                for s2 in slots
            ))
            if is_now:
                now_title = f"{sl.programme_title} · {sl.episode_label}".strip(" ·")
            elif idx == 1:
                next_title = f"{sl.programme_title}"
            slot_outs.append(
                ScheduleSlotOut(
                    id=sl.id,
                    programme_title=sl.programme_title,
                    episode_label=sl.episode_label,
                    start_utc=st,
                    end_utc=en,
                    restart_enabled=sl.restart_enabled and ch.catchup_window_seconds > 0,
                    is_now=is_now,
                )
            )
        out.append(
            ChannelOut(
                id=ch.id,
                callsign=ch.callsign,
                display_name=ch.display_name,
                badge=ch.badge,
                is_demo_live=ch.is_demo_live,
                catchup_window_seconds=ch.catchup_window_seconds,
                health_state=ch.health_state,
                now_playing=now_title,
                next_playing=next_title,
                schedule=slot_outs,
            )
        )
    return out


@app.get("/api/v1/subscriptions/{account_id}", response_model=SubscriptionOut)
def get_subscription(account_id: str, db: Session = Depends(get_db)) -> SubscriptionOut:
    sub = db.execute(select(UserSubscription).where(UserSubscription.account_id == account_id)).scalar_one_or_none()
    if not sub:
        raise HTTPException(status_code=404, detail="Subscription not found")
    plan = db.get(SubscriptionPlan, sub.plan_id)
    return SubscriptionOut(
        account_id=account_id,
        plan_id=sub.plan_id,
        plan_name=plan.name if plan else "Free",
        tier=plan.tier if plan else "free",
        ad_free=plan.ad_free if plan else False,
        status=sub.status,
        is_sandbox=sub.is_sandbox,
    )


@app.post("/api/v1/subscriptions/sandbox-event", response_model=SubscriptionOut)
def simulate_subscription_event(req: SubscriptionSimulateRequest, db: Session = Depends(get_db)) -> SubscriptionOut:
    """Idempotently process sandbox subscription provider event."""
    plan = db.get(SubscriptionPlan, req.plan_id)
    if not plan:
        raise HTTPException(status_code=404, detail="Plan not found")

    existing_event = db.execute(
        select(PaymentEvent).where(PaymentEvent.provider_event_id == req.provider_event_id)
    ).scalar_one_or_none()
    if existing_event is None:
        db.add(
            PaymentEvent(
                provider_event_id=req.provider_event_id,
                account_id=req.account_id,
                plan_id=req.plan_id,
                status="processed",
            )
        )
        sub = db.execute(
            select(UserSubscription).where(UserSubscription.account_id == req.account_id)
        ).scalar_one_or_none()
        if sub:
            sub.plan_id = req.plan_id
            sub.status = "active"
            sub.updated_at = datetime.now(timezone.utc)
        db.commit()

    return get_subscription(req.account_id, db)

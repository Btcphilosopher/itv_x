from __future__ import annotations

import uuid
from datetime import datetime, timedelta, timezone
from fastapi import HTTPException
from sqlalchemy import select
from sqlalchemy.orm import Session

from ..config import settings
from ..models import (
    AdCue,
    AvailabilityRule,
    Channel,
    Episode,
    PlaybackSession,
    Series,
    SourceAsset,
    SubscriptionPlan,
    UserProfile,
    UserSubscription,
)
from ..schemas import PlaybackAuthorizeRequest, PlaybackSessionOut
from ..security import sign_media_token


def _ensure_utc(dt: datetime | None) -> datetime | None:
    if dt is None:
        return None
    if dt.tzinfo is None:
        return dt.replace(tzinfo=timezone.utc)
    return dt.astimezone(timezone.utc)


def authorize_playback(
    db: Session,
    req: PlaybackAuthorizeRequest,
    base_url: str,
    account_id: str | None = None,
) -> PlaybackSessionOut:
    profile = db.get(UserProfile, req.profile_id)
    if not profile:
        raise HTTPException(status_code=404, detail="Profile not found")
    if account_id and profile.account_id != account_id:
        raise HTTPException(status_code=403, detail="Profile does not belong to authenticated account")

    territory = (req.territory or settings.default_territory).upper()
    now = datetime.now(timezone.utc)

    source_asset_id: str | None = None
    is_kids_eligible = True
    requires_premium = False
    target_is_live = req.target_type == "channel"

    if req.target_type == "episode":
        ep = db.get(Episode, req.target_id)
        if not ep:
            raise HTTPException(status_code=404, detail="Episode not found")
        series = db.get(Series, ep.series_id)
        if not series or series.publish_state != "published" or ep.publish_state != "published":
            raise HTTPException(status_code=403, detail="Content is not published")
        is_kids_eligible = series.is_kids_eligible
        source_asset_id = ep.source_asset_id
    elif req.target_type == "channel":
        ch = db.get(Channel, req.target_id)
        if not ch:
            raise HTTPException(status_code=404, detail="Channel not found")
        source_asset_id = ch.source_asset_id
    else:
        raise HTTPException(status_code=400, detail="Unsupported playback target_type")

    if profile.is_kids and not is_kids_eligible:
        raise HTTPException(status_code=403, detail="Content restricted on Kids profile")

    if not source_asset_id:
        raise HTTPException(status_code=409, detail="Media asset is not yet ready for playback")

    asset = db.get(SourceAsset, source_asset_id)
    if not asset or asset.pipeline_stage != "publish-ready":
        raise HTTPException(status_code=409, detail="Media pipeline verification incomplete")

    # Availability rule evaluation
    rule = db.execute(
        select(AvailabilityRule).where(
            AvailabilityRule.target_type == req.target_type,
            AvailabilityRule.target_id == req.target_id,
        )
    ).scalar_one_or_none()
    if rule:
        if not rule.is_available:
            raise HTTPException(status_code=403, detail=rule.unavailable_reason or "Content currently unavailable")
        allowed = {t.strip().upper() for t in rule.allowed_territories.split(",") if t.strip()}
        if allowed and territory not in allowed:
            raise HTTPException(status_code=403, detail=f"Not available in territory {territory}")
        win_start = _ensure_utc(rule.window_start_utc)
        win_end = _ensure_utc(rule.window_end_utc)
        if win_start and now < win_start:
            raise HTTPException(status_code=403, detail="Availability window has not started")
        if win_end and now > win_end:
            raise HTTPException(status_code=403, detail="Availability window has expired")
        requires_premium = rule.requires_premium

    # Subscription entitlement check
    user_sub = db.execute(
        select(UserSubscription).where(UserSubscription.account_id == profile.account_id)
    ).scalar_one_or_none()
    is_ad_free = False
    is_premium = False
    if user_sub and user_sub.status == "active":
        plan = db.get(SubscriptionPlan, user_sub.plan_id)
        if plan:
            is_ad_free = plan.ad_free
            is_premium = plan.tier == "premium"

    if requires_premium and not is_premium:
        raise HTTPException(status_code=402, detail="Premium entitlement required for this programme")

    expires_at = now + timedelta(seconds=settings.playback_session_ttl_seconds)
    session_id = f"ps_{uuid.uuid4().hex[:16]}"
    session_row = PlaybackSession(
        id=session_id,
        profile_id=profile.id,
        target_type=req.target_type,
        target_id=req.target_id,
        source_asset_id=asset.id,
        territory=territory,
        issued_at=now,
        expires_at=expires_at,
        revoked=False,
    )
    db.add(session_row)
    db.commit()

    expires_epoch = int(expires_at.timestamp())
    media_token = sign_media_token(session_id, asset.id, expires_epoch)
    clean_base = base_url.rstrip("/")
    stream_url = (
        f"{clean_base}/api/v1/media/signed/{session_id}/{asset.id}/master.m3u8"
        f"?expires={expires_epoch}&token={media_token}"
    )
    captions_url = (
        f"{clean_base}/api/v1/media/signed/{session_id}/{asset.id}/captions_en.vtt"
        f"?expires={expires_epoch}&token={media_token}"
    )

    ad_label = None
    ad_dur = 0
    if not is_ad_free and not target_is_live:
        cue = db.execute(select(AdCue)).scalars().first()
        if cue:
            ad_label = cue.label
            ad_dur = cue.duration_seconds

    return PlaybackSessionOut(
        session_id=session_id,
        target_type=req.target_type,
        target_id=req.target_id,
        stream_url=stream_url,
        captions_url=captions_url,
        expires_at=expires_at,
        actual_duration_seconds=asset.duration_seconds,
        provenance_label=asset.provenance_label,
        ad_cue_label=ad_label,
        ad_cue_duration_seconds=ad_dur,
    )

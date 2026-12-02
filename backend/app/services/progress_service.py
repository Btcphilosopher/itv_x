from __future__ import annotations

from datetime import datetime, timezone
from sqlalchemy import select
from sqlalchemy.orm import Session

from ..models import WatchProgress
from ..schemas import ProgressOut, ProgressUpsertRequest


def _ensure_utc(dt: datetime) -> datetime:
    if dt.tzinfo is None:
        return dt.replace(tzinfo=timezone.utc)
    return dt.astimezone(timezone.utc)


def upsert_progress(db: Session, req: ProgressUpsertRequest) -> ProgressOut:
    """Apply progress update using a documented conflict policy.

    Conflict Policy:
    1. Reject duplicate/out-of-order updates for the SAME playback_session_id
       if update_sequence <= existing.update_sequence (unless intentional restart).
    2. Never blindly pick max(position):
       - If is_intentional_restart is True (or completion_state == 'restarted'),
         accept the lower position as the new resume point while preserving
         accumulated_watch_seconds.
       - Across different sessions/devices, prefer the newer observed_at timestamp.
         Ignore stale delayed updates older than existing.observed_at.
    3. Keep resume position_seconds strictly separate from accumulated_watch_seconds.
    """
    incoming_obs = _ensure_utc(req.observed_at)
    clamped_pos = max(0.0, min(req.position_seconds, req.duration_seconds))

    existing = db.execute(
        select(WatchProgress).where(
            WatchProgress.profile_id == req.profile_id,
            WatchProgress.episode_id == req.episode_id,
        )
    ).scalar_one_or_none()

    if existing is None:
        state = req.completion_state
        if state != "restarted" and req.duration_seconds > 0 and clamped_pos >= req.duration_seconds * 0.92:
            state = "completed"
        row = WatchProgress(
            profile_id=req.profile_id,
            episode_id=req.episode_id,
            playback_session_id=req.playback_session_id,
            position_seconds=clamped_pos,
            duration_seconds=req.duration_seconds,
            accumulated_watch_seconds=req.watch_delta_seconds,
            update_sequence=req.update_sequence,
            observed_at=incoming_obs,
            completion_state=state,
            updated_at=datetime.now(timezone.utc),
        )
        db.add(row)
        db.commit()
        db.refresh(row)
        return _to_out(row, accepted=True, resolution="created")

    existing_obs = _ensure_utc(existing.observed_at)

    # Same session out-of-order / duplicate check
    if existing.playback_session_id == req.playback_session_id:
        if not req.is_intentional_restart and req.update_sequence <= existing.update_sequence:
            return _to_out(existing, accepted=False, resolution="ignored_stale_sequence")
    else:
        # Multi-device / cross-session check: reject stale updates older than latest observed_at
        if not req.is_intentional_restart and incoming_obs < existing_obs:
            return _to_out(existing, accepted=False, resolution="ignored_stale_timestamp")

    if req.is_intentional_restart or req.completion_state == "restarted":
        new_state = "in_progress"
        resolution = "applied_intentional_restart"
    else:
        if req.duration_seconds > 0 and clamped_pos >= req.duration_seconds * 0.92:
            new_state = "completed"
        else:
            new_state = "in_progress"
        resolution = "applied_latest_observation"

    existing.playback_session_id = req.playback_session_id
    existing.position_seconds = clamped_pos
    existing.duration_seconds = req.duration_seconds
    existing.accumulated_watch_seconds = round(existing.accumulated_watch_seconds + req.watch_delta_seconds, 2)
    existing.update_sequence = req.update_sequence
    existing.observed_at = incoming_obs
    existing.completion_state = new_state
    existing.updated_at = datetime.now(timezone.utc)

    db.commit()
    db.refresh(existing)
    return _to_out(existing, accepted=True, resolution=resolution)


def _to_out(row: WatchProgress, accepted: bool, resolution: str) -> ProgressOut:
    return ProgressOut(
        profile_id=row.profile_id,
        episode_id=row.episode_id,
        playback_session_id=row.playback_session_id,
        position_seconds=row.position_seconds,
        duration_seconds=row.duration_seconds,
        accumulated_watch_seconds=row.accumulated_watch_seconds,
        update_sequence=row.update_sequence,
        observed_at=_ensure_utc(row.observed_at),
        completion_state=row.completion_state,
        updated_at=_ensure_utc(row.updated_at),
        accepted=accepted,
        conflict_resolution=resolution,
    )

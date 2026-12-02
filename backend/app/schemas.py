from __future__ import annotations

from datetime import datetime
from typing import Optional
from pydantic import BaseModel, Field


class BrandConfigOut(BaseModel):
    wordmark_prefix: str
    wordmark_suffix: str
    accent_hex: str
    concept_notice: str


class SignInRequest(BaseModel):
    email: str
    password: str


class RecoverRequest(BaseModel):
    email: str


class RecoverConfirmRequest(BaseModel):
    email: str
    recovery_code: str
    new_password: str


class AuthResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    account_id: str
    email: str
    territory: str
    profiles: list["ProfileOut"]


class ProfileOut(BaseModel):
    id: str
    account_id: str
    name: str
    is_kids: bool
    avatar_color: str
    preferred_genres: list[str]
    personalization_enabled: bool
    timezone_id: str


class ProfilePreferencesPatch(BaseModel):
    personalization_enabled: Optional[bool] = None
    timezone_id: Optional[str] = None
    preferred_genres: Optional[list[str]] = None


class CaptionTrackOut(BaseModel):
    language: str
    label: str
    format: str


class AudioTrackOut(BaseModel):
    language: str
    label: str
    channels: int
    codec: str


class RenditionOut(BaseModel):
    label: str
    width: int
    height: int
    bitrate_bps: int


class EpisodeOut(BaseModel):
    id: str
    series_id: str
    season_number: int
    episode_number: int
    title: str
    synopsis: str
    editorial_duration_minutes: int
    actual_duration_seconds: float
    intro_start_seconds: Optional[float] = None
    intro_end_seconds: Optional[float] = None
    thumbnail_key: str
    is_available: bool
    unavailable_reason: Optional[str] = None
    requires_premium: bool = False
    is_test_footage: bool = True
    provenance_label: str = "Authorised synthetic test footage · Multi-rendition HLS"
    renditions: list[RenditionOut] = Field(default_factory=list)
    captions: list[CaptionTrackOut] = Field(default_factory=list)
    audio_tracks: list[AudioTrackOut] = Field(default_factory=list)


class SeasonOut(BaseModel):
    id: str
    season_number: int
    title: str
    episodes: list[EpisodeOut]


class ProgrammeOut(BaseModel):
    id: str
    title: str
    tagline: str
    synopsis: str
    genre: str
    badge: str
    collections: list[str]
    is_kids_eligible: bool
    is_featured: bool
    total_episodes: int
    hero_image_key: str
    is_available: bool = True
    unavailable_reason: Optional[str] = None
    seasons: list[SeasonOut] = Field(default_factory=list)
    episodes: list[EpisodeOut] = Field(default_factory=list)


class SearchResponse(BaseModel):
    query: str
    genre: Optional[str] = None
    programmes: list[ProgrammeOut]
    episodes: list[EpisodeOut]


class PlaybackAuthorizeRequest(BaseModel):
    profile_id: str
    target_type: str = "episode"  # episode | channel
    target_id: str
    territory: Optional[str] = None


class PlaybackSessionOut(BaseModel):
    session_id: str
    target_type: str
    target_id: str
    stream_url: str
    captions_url: Optional[str] = None
    expires_at: datetime
    actual_duration_seconds: float
    provenance_label: str
    ad_cue_label: Optional[str] = None
    ad_cue_duration_seconds: int = 0


class ProgressUpsertRequest(BaseModel):
    profile_id: str
    episode_id: str
    playback_session_id: str
    position_seconds: float = Field(ge=0.0)
    duration_seconds: float = Field(gt=0.0)
    watch_delta_seconds: float = Field(default=0.0, ge=0.0)
    update_sequence: int = Field(ge=0)
    observed_at: datetime
    completion_state: str = "in_progress"  # in_progress | completed | restarted
    is_intentional_restart: bool = False


class ProgressOut(BaseModel):
    profile_id: str
    episode_id: str
    playback_session_id: str
    position_seconds: float
    duration_seconds: float
    accumulated_watch_seconds: float
    update_sequence: int
    observed_at: datetime
    completion_state: str
    updated_at: datetime
    accepted: bool = True
    conflict_resolution: str = "applied"


class WatchlistToggleRequest(BaseModel):
    profile_id: str
    programme_id: str


class ScheduleSlotOut(BaseModel):
    id: str
    programme_title: str
    episode_label: str
    start_utc: datetime
    end_utc: datetime
    restart_enabled: bool
    is_now: bool


class ChannelOut(BaseModel):
    id: str
    callsign: str
    display_name: str
    badge: str
    is_demo_live: bool
    catchup_window_seconds: int
    health_state: str
    now_playing: str
    next_playing: str
    schedule: list[ScheduleSlotOut]


class SubscriptionOut(BaseModel):
    account_id: str
    plan_id: str
    plan_name: str
    tier: str
    ad_free: bool
    status: str
    is_sandbox: bool


class SubscriptionSimulateRequest(BaseModel):
    account_id: str
    plan_id: str
    provider_event_id: str

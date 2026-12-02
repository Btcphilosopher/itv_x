from __future__ import annotations

from datetime import datetime, timezone
from sqlalchemy import (
    Boolean,
    DateTime,
    Float,
    ForeignKey,
    Integer,
    String,
    Text,
    UniqueConstraint,
)
from sqlalchemy.orm import Mapped, mapped_column, relationship

from .database import Base


def utcnow() -> datetime:
    return datetime.now(timezone.utc)


class BrandConfig(Base):
    __tablename__ = "brand_configs"

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    wordmark_prefix: Mapped[str] = mapped_column(String(32), default="vista")
    wordmark_suffix: Mapped[str] = mapped_column(String(8), default="X")
    accent_hex: Mapped[str] = mapped_column(String(16), default="#DFFF24")
    concept_notice: Mapped[str] = mapped_column(
        String(160), default="Independent design concept · Illustrative programmes"
    )
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class Account(Base):
    __tablename__ = "accounts"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    email: Mapped[str] = mapped_column(String(255), unique=True, index=True)
    password_hash: Mapped[str] = mapped_column(String(255))
    territory: Mapped[str] = mapped_column(String(8), default="GB")
    recovery_code_hash: Mapped[str | None] = mapped_column(String(255), nullable=True)
    is_active: Mapped[bool] = mapped_column(Boolean, default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)

    profiles: Mapped[list["UserProfile"]] = relationship(back_populates="account", cascade="all, delete-orphan")


class UserProfile(Base):
    __tablename__ = "user_profiles"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    account_id: Mapped[str] = mapped_column(ForeignKey("accounts.id", ondelete="CASCADE"), index=True)
    name: Mapped[str] = mapped_column(String(64))
    is_kids: Mapped[bool] = mapped_column(Boolean, default=False)
    avatar_color: Mapped[str] = mapped_column(String(16), default="#DFFF24")
    preferred_genres: Mapped[str] = mapped_column(String(255), default="Drama,Mystery")
    personalization_enabled: Mapped[bool] = mapped_column(Boolean, default=True)
    timezone_id: Mapped[str] = mapped_column(String(64), default="Europe/London")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)

    account: Mapped["Account"] = relationship(back_populates="profiles")


class Series(Base):
    __tablename__ = "series"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    title: Mapped[str] = mapped_column(String(160), index=True)
    tagline: Mapped[str] = mapped_column(String(240), default="")
    synopsis: Mapped[str] = mapped_column(Text)
    genre: Mapped[str] = mapped_column(String(64), index=True)
    badge: Mapped[str] = mapped_column(String(64), default="")
    collections_csv: Mapped[str] = mapped_column(String(255), default="Recommended")
    is_kids_eligible: Mapped[bool] = mapped_column(Boolean, default=True)
    is_featured: Mapped[bool] = mapped_column(Boolean, default=False)
    featured_rank: Mapped[int] = mapped_column(Integer, default=99)
    total_episodes: Mapped[int] = mapped_column(Integer, default=1)
    publish_state: Mapped[str] = mapped_column(String(32), default="published")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)

    seasons: Mapped[list["Season"]] = relationship(back_populates="series", cascade="all, delete-orphan")


class Season(Base):
    __tablename__ = "seasons"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    series_id: Mapped[str] = mapped_column(ForeignKey("series.id", ondelete="CASCADE"), index=True)
    season_number: Mapped[int] = mapped_column(Integer)
    title: Mapped[str] = mapped_column(String(120))

    series: Mapped["Series"] = relationship(back_populates="seasons")
    episodes: Mapped[list["Episode"]] = relationship(back_populates="season", cascade="all, delete-orphan")


class SourceAsset(Base):
    __tablename__ = "source_assets"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    filename: Mapped[str] = mapped_column(String(255))
    media_type: Mapped[str] = mapped_column(String(32), default="vod")  # vod | live
    pipeline_stage: Mapped[str] = mapped_column(String(32), default="publish-ready")
    validation_state: Mapped[str] = mapped_column(String(32), default="verified")
    duration_seconds: Mapped[float] = mapped_column(Float, default=24.0)
    width: Mapped[int] = mapped_column(Integer, default=1280)
    height: Mapped[int] = mapped_column(Integer, default=720)
    codec_summary: Mapped[str] = mapped_column(String(120), default="h264/aac")
    s3_prefix: Mapped[str] = mapped_column(String(255))
    provenance_label: Mapped[str] = mapped_column(
        String(160), default="Authorised synthetic test footage · Multi-rendition HLS"
    )
    is_test_footage: Mapped[bool] = mapped_column(Boolean, default=True)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class StreamingRendition(Base):
    __tablename__ = "streaming_renditions"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    source_asset_id: Mapped[str] = mapped_column(ForeignKey("source_assets.id", ondelete="CASCADE"), index=True)
    label: Mapped[str] = mapped_column(String(32))  # 720p, 480p, 360p
    width: Mapped[int] = mapped_column(Integer)
    height: Mapped[int] = mapped_column(Integer)
    bitrate_bps: Mapped[int] = mapped_column(Integer)
    playlist_key: Mapped[str] = mapped_column(String(255))


class CaptionTrack(Base):
    __tablename__ = "caption_tracks"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    source_asset_id: Mapped[str] = mapped_column(ForeignKey("source_assets.id", ondelete="CASCADE"), index=True)
    language: Mapped[str] = mapped_column(String(16), default="en")
    label: Mapped[str] = mapped_column(String(64), default="English (CC)")
    format: Mapped[str] = mapped_column(String(16), default="text/vtt")
    track_key: Mapped[str] = mapped_column(String(255))


class AudioTrack(Base):
    __tablename__ = "audio_tracks"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    source_asset_id: Mapped[str] = mapped_column(ForeignKey("source_assets.id", ondelete="CASCADE"), index=True)
    language: Mapped[str] = mapped_column(String(16), default="en")
    label: Mapped[str] = mapped_column(String(64), default="English Stereo")
    channels: Mapped[int] = mapped_column(Integer, default=2)
    codec: Mapped[str] = mapped_column(String(32), default="mp4a.40.2")


class ArtworkAsset(Base):
    __tablename__ = "artwork_assets"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    entity_type: Mapped[str] = mapped_column(String(32), index=True)  # series | episode | film | channel
    entity_id: Mapped[str] = mapped_column(String(64), index=True)
    role: Mapped[str] = mapped_column(String(32), default="hero")  # hero | thumbnail
    resource_key: Mapped[str] = mapped_column(String(120))
    aspect_ratio: Mapped[str] = mapped_column(String(16), default="16:9")


class Episode(Base):
    __tablename__ = "episodes"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    series_id: Mapped[str] = mapped_column(ForeignKey("series.id", ondelete="CASCADE"), index=True)
    season_id: Mapped[str] = mapped_column(ForeignKey("seasons.id", ondelete="CASCADE"), index=True)
    episode_number: Mapped[int] = mapped_column(Integer)
    title: Mapped[str] = mapped_column(String(160))
    synopsis: Mapped[str] = mapped_column(Text)
    editorial_duration_minutes: Mapped[int] = mapped_column(Integer, default=45)
    actual_duration_seconds: Mapped[float] = mapped_column(Float, default=24.0)
    intro_start_seconds: Mapped[float | None] = mapped_column(Float, nullable=True)
    intro_end_seconds: Mapped[float | None] = mapped_column(Float, nullable=True)
    source_asset_id: Mapped[str | None] = mapped_column(ForeignKey("source_assets.id"), nullable=True)
    publish_state: Mapped[str] = mapped_column(String(32), default="published")

    season: Mapped["Season"] = relationship(back_populates="episodes")


class Film(Base):
    __tablename__ = "films"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    title: Mapped[str] = mapped_column(String(160))
    synopsis: Mapped[str] = mapped_column(Text)
    genre: Mapped[str] = mapped_column(String(64))
    release_year: Mapped[int] = mapped_column(Integer, default=2026)
    actual_duration_seconds: Mapped[float] = mapped_column(Float, default=20.0)
    source_asset_id: Mapped[str | None] = mapped_column(ForeignKey("source_assets.id"), nullable=True)
    publish_state: Mapped[str] = mapped_column(String(32), default="published")


class Channel(Base):
    __tablename__ = "channels"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    callsign: Mapped[str] = mapped_column(String(32))
    display_name: Mapped[str] = mapped_column(String(64))
    badge: Mapped[str] = mapped_column(String(32), default="Demo live")
    is_demo_live: Mapped[bool] = mapped_column(Boolean, default=True)
    catchup_window_seconds: Mapped[int] = mapped_column(Integer, default=0)
    health_state: Mapped[str] = mapped_column(String(32), default="healthy")
    source_asset_id: Mapped[str] = mapped_column(ForeignKey("source_assets.id"))


class BroadcastSchedule(Base):
    __tablename__ = "broadcast_schedules"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    channel_id: Mapped[str] = mapped_column(ForeignKey("channels.id", ondelete="CASCADE"), index=True)
    programme_title: Mapped[str] = mapped_column(String(160))
    episode_label: Mapped[str] = mapped_column(String(120), default="")
    start_utc: Mapped[datetime] = mapped_column(DateTime(timezone=True), index=True)
    end_utc: Mapped[datetime] = mapped_column(DateTime(timezone=True), index=True)
    restart_enabled: Mapped[bool] = mapped_column(Boolean, default=False)


class AvailabilityRule(Base):
    __tablename__ = "availability_rules"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    target_type: Mapped[str] = mapped_column(String(32), index=True)  # episode | series | channel | film
    target_id: Mapped[str] = mapped_column(String(64), index=True)
    allowed_territories: Mapped[str] = mapped_column(String(120), default="GB,IE")
    requires_premium: Mapped[bool] = mapped_column(Boolean, default=False)
    is_available: Mapped[bool] = mapped_column(Boolean, default=True)
    unavailable_reason: Mapped[str | None] = mapped_column(String(200), nullable=True)
    window_start_utc: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)
    window_end_utc: Mapped[datetime | None] = mapped_column(DateTime(timezone=True), nullable=True)


class PlaybackSession(Base):
    __tablename__ = "playback_sessions"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    profile_id: Mapped[str] = mapped_column(ForeignKey("user_profiles.id", ondelete="CASCADE"), index=True)
    target_type: Mapped[str] = mapped_column(String(32))  # episode | channel
    target_id: Mapped[str] = mapped_column(String(64))
    source_asset_id: Mapped[str] = mapped_column(String(64))
    territory: Mapped[str] = mapped_column(String(8), default="GB")
    issued_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)
    expires_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    revoked: Mapped[bool] = mapped_column(Boolean, default=False)


class WatchProgress(Base):
    __tablename__ = "watch_progress"
    __table_args__ = (UniqueConstraint("profile_id", "episode_id", name="uq_profile_episode"),)

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    profile_id: Mapped[str] = mapped_column(ForeignKey("user_profiles.id", ondelete="CASCADE"), index=True)
    episode_id: Mapped[str] = mapped_column(ForeignKey("episodes.id", ondelete="CASCADE"), index=True)
    playback_session_id: Mapped[str] = mapped_column(String(64))
    position_seconds: Mapped[float] = mapped_column(Float, default=0.0)
    duration_seconds: Mapped[float] = mapped_column(Float, default=0.0)
    accumulated_watch_seconds: Mapped[float] = mapped_column(Float, default=0.0)
    update_sequence: Mapped[int] = mapped_column(Integer, default=0)
    observed_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)
    completion_state: Mapped[str] = mapped_column(String(32), default="in_progress")
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class WatchlistItem(Base):
    __tablename__ = "watchlist_items"
    __table_args__ = (UniqueConstraint("profile_id", "programme_id", name="uq_profile_programme"),)

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    profile_id: Mapped[str] = mapped_column(ForeignKey("user_profiles.id", ondelete="CASCADE"), index=True)
    programme_id: Mapped[str] = mapped_column(ForeignKey("series.id", ondelete="CASCADE"), index=True)
    added_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class SubscriptionPlan(Base):
    __tablename__ = "subscription_plans"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    name: Mapped[str] = mapped_column(String(80))
    tier: Mapped[str] = mapped_column(String(32))  # free | premium
    price_pence_monthly: Mapped[int] = mapped_column(Integer, default=0)
    ad_free: Mapped[bool] = mapped_column(Boolean, default=False)


class UserSubscription(Base):
    __tablename__ = "user_subscriptions"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    account_id: Mapped[str] = mapped_column(ForeignKey("accounts.id", ondelete="CASCADE"), unique=True)
    plan_id: Mapped[str] = mapped_column(ForeignKey("subscription_plans.id"))
    status: Mapped[str] = mapped_column(String(32), default="active")
    is_sandbox: Mapped[bool] = mapped_column(Boolean, default=True)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class PaymentEvent(Base):
    __tablename__ = "payment_events"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    provider_event_id: Mapped[str] = mapped_column(String(120), unique=True, index=True)
    account_id: Mapped[str] = mapped_column(String(64))
    plan_id: Mapped[str] = mapped_column(String(64))
    status: Mapped[str] = mapped_column(String(32))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utcnow)


class AdCue(Base):
    __tablename__ = "ad_cues"

    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    label: Mapped[str] = mapped_column(String(120))
    duration_seconds: Mapped[int] = mapped_column(Integer, default=5)
    is_test_advert: Mapped[bool] = mapped_column(Boolean, default=True)

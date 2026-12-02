"""Initial VistaX streaming platform schema.

Revision ID: 0001_initial
Revises:
Create Date: 2026-12-01
"""
from __future__ import annotations

from alembic import op
import sqlalchemy as sa

revision = "0001_initial"
down_revision = None
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.create_table(
        "brand_configs",
        sa.Column("id", sa.Integer(), primary_key=True),
        sa.Column("wordmark_prefix", sa.String(32), nullable=False),
        sa.Column("wordmark_suffix", sa.String(8), nullable=False),
        sa.Column("accent_hex", sa.String(16), nullable=False),
        sa.Column("concept_notice", sa.String(160), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_table(
        "accounts",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("email", sa.String(255), nullable=False, unique=True),
        sa.Column("password_hash", sa.String(255), nullable=False),
        sa.Column("territory", sa.String(8), nullable=False),
        sa.Column("recovery_code_hash", sa.String(255), nullable=True),
        sa.Column("is_active", sa.Boolean(), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_table(
        "user_profiles",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("account_id", sa.String(64), sa.ForeignKey("accounts.id", ondelete="CASCADE"), nullable=False),
        sa.Column("name", sa.String(64), nullable=False),
        sa.Column("is_kids", sa.Boolean(), nullable=False),
        sa.Column("avatar_color", sa.String(16), nullable=False),
        sa.Column("preferred_genres", sa.String(255), nullable=False),
        sa.Column("personalization_enabled", sa.Boolean(), nullable=False),
        sa.Column("timezone_id", sa.String(64), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_table(
        "series",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("title", sa.String(160), nullable=False),
        sa.Column("tagline", sa.String(240), nullable=False),
        sa.Column("synopsis", sa.Text(), nullable=False),
        sa.Column("genre", sa.String(64), nullable=False),
        sa.Column("badge", sa.String(64), nullable=False),
        sa.Column("collections_csv", sa.String(255), nullable=False),
        sa.Column("is_kids_eligible", sa.Boolean(), nullable=False),
        sa.Column("is_featured", sa.Boolean(), nullable=False),
        sa.Column("featured_rank", sa.Integer(), nullable=False),
        sa.Column("total_episodes", sa.Integer(), nullable=False),
        sa.Column("publish_state", sa.String(32), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_table(
        "seasons",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("series_id", sa.String(64), sa.ForeignKey("series.id", ondelete="CASCADE"), nullable=False),
        sa.Column("season_number", sa.Integer(), nullable=False),
        sa.Column("title", sa.String(120), nullable=False),
    )
    op.create_table(
        "source_assets",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("filename", sa.String(255), nullable=False),
        sa.Column("media_type", sa.String(32), nullable=False),
        sa.Column("pipeline_stage", sa.String(32), nullable=False),
        sa.Column("validation_state", sa.String(32), nullable=False),
        sa.Column("duration_seconds", sa.Float(), nullable=False),
        sa.Column("width", sa.Integer(), nullable=False),
        sa.Column("height", sa.Integer(), nullable=False),
        sa.Column("codec_summary", sa.String(120), nullable=False),
        sa.Column("s3_prefix", sa.String(255), nullable=False),
        sa.Column("provenance_label", sa.String(160), nullable=False),
        sa.Column("is_test_footage", sa.Boolean(), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_table(
        "streaming_renditions",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("source_asset_id", sa.String(64), sa.ForeignKey("source_assets.id", ondelete="CASCADE"), nullable=False),
        sa.Column("label", sa.String(32), nullable=False),
        sa.Column("width", sa.Integer(), nullable=False),
        sa.Column("height", sa.Integer(), nullable=False),
        sa.Column("bitrate_bps", sa.Integer(), nullable=False),
        sa.Column("playlist_key", sa.String(255), nullable=False),
    )
    op.create_table(
        "caption_tracks",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("source_asset_id", sa.String(64), sa.ForeignKey("source_assets.id", ondelete="CASCADE"), nullable=False),
        sa.Column("language", sa.String(16), nullable=False),
        sa.Column("label", sa.String(64), nullable=False),
        sa.Column("format", sa.String(16), nullable=False),
        sa.Column("track_key", sa.String(255), nullable=False),
    )
    op.create_table(
        "audio_tracks",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("source_asset_id", sa.String(64), sa.ForeignKey("source_assets.id", ondelete="CASCADE"), nullable=False),
        sa.Column("language", sa.String(16), nullable=False),
        sa.Column("label", sa.String(64), nullable=False),
        sa.Column("channels", sa.Integer(), nullable=False),
        sa.Column("codec", sa.String(32), nullable=False),
    )
    op.create_table(
        "artwork_assets",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("entity_type", sa.String(32), nullable=False),
        sa.Column("entity_id", sa.String(64), nullable=False),
        sa.Column("role", sa.String(32), nullable=False),
        sa.Column("resource_key", sa.String(120), nullable=False),
        sa.Column("aspect_ratio", sa.String(16), nullable=False),
    )
    op.create_table(
        "episodes",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("series_id", sa.String(64), sa.ForeignKey("series.id", ondelete="CASCADE"), nullable=False),
        sa.Column("season_id", sa.String(64), sa.ForeignKey("seasons.id", ondelete="CASCADE"), nullable=False),
        sa.Column("episode_number", sa.Integer(), nullable=False),
        sa.Column("title", sa.String(160), nullable=False),
        sa.Column("synopsis", sa.Text(), nullable=False),
        sa.Column("editorial_duration_minutes", sa.Integer(), nullable=False),
        sa.Column("actual_duration_seconds", sa.Float(), nullable=False),
        sa.Column("intro_start_seconds", sa.Float(), nullable=True),
        sa.Column("intro_end_seconds", sa.Float(), nullable=True),
        sa.Column("source_asset_id", sa.String(64), sa.ForeignKey("source_assets.id"), nullable=True),
        sa.Column("publish_state", sa.String(32), nullable=False),
    )
    op.create_table(
        "films",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("title", sa.String(160), nullable=False),
        sa.Column("synopsis", sa.Text(), nullable=False),
        sa.Column("genre", sa.String(64), nullable=False),
        sa.Column("release_year", sa.Integer(), nullable=False),
        sa.Column("actual_duration_seconds", sa.Float(), nullable=False),
        sa.Column("source_asset_id", sa.String(64), sa.ForeignKey("source_assets.id"), nullable=True),
        sa.Column("publish_state", sa.String(32), nullable=False),
    )
    op.create_table(
        "channels",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("callsign", sa.String(32), nullable=False),
        sa.Column("display_name", sa.String(64), nullable=False),
        sa.Column("badge", sa.String(32), nullable=False),
        sa.Column("is_demo_live", sa.Boolean(), nullable=False),
        sa.Column("catchup_window_seconds", sa.Integer(), nullable=False),
        sa.Column("health_state", sa.String(32), nullable=False),
        sa.Column("source_asset_id", sa.String(64), sa.ForeignKey("source_assets.id"), nullable=False),
    )
    op.create_table(
        "broadcast_schedules",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("channel_id", sa.String(64), sa.ForeignKey("channels.id", ondelete="CASCADE"), nullable=False),
        sa.Column("programme_title", sa.String(160), nullable=False),
        sa.Column("episode_label", sa.String(120), nullable=False),
        sa.Column("start_utc", sa.DateTime(timezone=True), nullable=False),
        sa.Column("end_utc", sa.DateTime(timezone=True), nullable=False),
        sa.Column("restart_enabled", sa.Boolean(), nullable=False),
    )
    op.create_table(
        "availability_rules",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("target_type", sa.String(32), nullable=False),
        sa.Column("target_id", sa.String(64), nullable=False),
        sa.Column("allowed_territories", sa.String(120), nullable=False),
        sa.Column("requires_premium", sa.Boolean(), nullable=False),
        sa.Column("is_available", sa.Boolean(), nullable=False),
        sa.Column("unavailable_reason", sa.String(200), nullable=True),
        sa.Column("window_start_utc", sa.DateTime(timezone=True), nullable=True),
        sa.Column("window_end_utc", sa.DateTime(timezone=True), nullable=True),
    )
    op.create_table(
        "playback_sessions",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("profile_id", sa.String(64), sa.ForeignKey("user_profiles.id", ondelete="CASCADE"), nullable=False),
        sa.Column("target_type", sa.String(32), nullable=False),
        sa.Column("target_id", sa.String(64), nullable=False),
        sa.Column("source_asset_id", sa.String(64), nullable=False),
        sa.Column("territory", sa.String(8), nullable=False),
        sa.Column("issued_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("expires_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("revoked", sa.Boolean(), nullable=False),
    )
    op.create_table(
        "watch_progress",
        sa.Column("id", sa.Integer(), primary_key=True, autoincrement=True),
        sa.Column("profile_id", sa.String(64), sa.ForeignKey("user_profiles.id", ondelete="CASCADE"), nullable=False),
        sa.Column("episode_id", sa.String(64), sa.ForeignKey("episodes.id", ondelete="CASCADE"), nullable=False),
        sa.Column("playback_session_id", sa.String(64), nullable=False),
        sa.Column("position_seconds", sa.Float(), nullable=False),
        sa.Column("duration_seconds", sa.Float(), nullable=False),
        sa.Column("accumulated_watch_seconds", sa.Float(), nullable=False),
        sa.Column("update_sequence", sa.Integer(), nullable=False),
        sa.Column("observed_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("completion_state", sa.String(32), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
        sa.UniqueConstraint("profile_id", "episode_id", name="uq_profile_episode"),
    )
    op.create_table(
        "watchlist_items",
        sa.Column("id", sa.Integer(), primary_key=True, autoincrement=True),
        sa.Column("profile_id", sa.String(64), sa.ForeignKey("user_profiles.id", ondelete="CASCADE"), nullable=False),
        sa.Column("programme_id", sa.String(64), sa.ForeignKey("series.id", ondelete="CASCADE"), nullable=False),
        sa.Column("added_at", sa.DateTime(timezone=True), nullable=False),
        sa.UniqueConstraint("profile_id", "programme_id", name="uq_profile_programme"),
    )
    op.create_table(
        "subscription_plans",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("name", sa.String(80), nullable=False),
        sa.Column("tier", sa.String(32), nullable=False),
        sa.Column("price_pence_monthly", sa.Integer(), nullable=False),
        sa.Column("ad_free", sa.Boolean(), nullable=False),
    )
    op.create_table(
        "user_subscriptions",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("account_id", sa.String(64), sa.ForeignKey("accounts.id", ondelete="CASCADE"), unique=True, nullable=False),
        sa.Column("plan_id", sa.String(64), sa.ForeignKey("subscription_plans.id"), nullable=False),
        sa.Column("status", sa.String(32), nullable=False),
        sa.Column("is_sandbox", sa.Boolean(), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_table(
        "payment_events",
        sa.Column("id", sa.Integer(), primary_key=True, autoincrement=True),
        sa.Column("provider_event_id", sa.String(120), unique=True, nullable=False),
        sa.Column("account_id", sa.String(64), nullable=False),
        sa.Column("plan_id", sa.String(64), nullable=False),
        sa.Column("status", sa.String(32), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
    )
    op.create_table(
        "ad_cues",
        sa.Column("id", sa.String(64), primary_key=True),
        sa.Column("label", sa.String(120), nullable=False),
        sa.Column("duration_seconds", sa.Integer(), nullable=False),
        sa.Column("is_test_advert", sa.Boolean(), nullable=False),
    )


def downgrade() -> None:
    for table in [
        "ad_cues", "payment_events", "user_subscriptions", "subscription_plans",
        "watchlist_items", "watch_progress", "playback_sessions", "availability_rules",
        "broadcast_schedules", "channels", "films", "episodes", "artwork_assets",
        "audio_tracks", "caption_tracks", "streaming_renditions", "source_assets",
        "seasons", "series", "user_profiles", "accounts", "brand_configs",
    ]:
        op.drop_table(table)

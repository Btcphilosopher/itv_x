from __future__ import annotations

import os
import secrets
from pathlib import Path
from pydantic_settings import BaseSettings, SettingsConfigDict


BACKEND_ROOT = Path(__file__).resolve().parents[1]


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=str(BACKEND_ROOT / ".env"),
        env_file_encoding="utf-8",
        extra="ignore",
    )

    app_env: str = "development"
    brand_prefix: str = "vista"
    brand_suffix: str = "X"
    brand_notice: str = "Independent design concept · Illustrative programmes"
    default_territory: str = "GB"

    database_url: str = f"sqlite:///{BACKEND_ROOT / 'vistax_dev.db'}"

    s3_endpoint_url: str = ""
    s3_access_key: str = ""
    s3_secret_key: str = ""
    s3_bucket: str = "vistax-media"
    s3_use_local_fallback: bool = True

    jwt_secret: str = os.environ.get("JWT_SECRET") or secrets.token_urlsafe(32)
    signing_secret: str = os.environ.get("SIGNING_SECRET") or secrets.token_urlsafe(32)
    access_token_ttl_seconds: int = 3600
    playback_session_ttl_seconds: int = 180

    media_fixtures_dir: Path = BACKEND_ROOT / "media_fixtures" / "hls"
    media_storage_dir: Path = BACKEND_ROOT / "media_storage"


settings = Settings()

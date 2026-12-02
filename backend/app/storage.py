from __future__ import annotations

from pathlib import Path
from typing import Optional
import boto3
from botocore.exceptions import BotoCoreError, ClientError

from .config import settings


class MediaStorage:
    """S3-compatible media storage with automatic local fixture mirror for standalone/dev runs."""

    def __init__(self) -> None:
        self._s3 = None
        if settings.s3_endpoint_url and settings.s3_access_key and settings.s3_secret_key:
            try:
                self._s3 = boto3.client(
                    "s3",
                    endpoint_url=settings.s3_endpoint_url,
                    aws_access_key_id=settings.s3_access_key,
                    aws_secret_access_key=settings.s3_secret_key,
                )
            except Exception:
                self._s3 = None

    def ensure_bucket(self) -> None:
        if not self._s3:
            return
        try:
            self._s3.head_bucket(Bucket=settings.s3_bucket)
        except ClientError:
            try:
                self._s3.create_bucket(Bucket=settings.s3_bucket)
            except (BotoCoreError, ClientError):
                pass

    def sync_directory_to_s3(self, local_dir: Path, prefix: str) -> None:
        if not self._s3 or not local_dir.exists():
            return
        self.ensure_bucket()
        for file_path in local_dir.rglob("*"):
            if file_path.is_file():
                rel = file_path.relative_to(local_dir).as_posix()
                key = f"{prefix.rstrip('/')}/{rel}"
                try:
                    self._s3.upload_file(str(file_path), settings.s3_bucket, key)
                except (BotoCoreError, ClientError):
                    pass

    def read_bytes(self, asset_prefix: str, subpath: str) -> Optional[bytes]:
        # Prevent path traversal strictly
        clean_sub = subpath.lstrip("/")
        if ".." in Path(clean_sub).parts:
            return None

        if self._s3:
            key = f"{asset_prefix.strip('/')}/{clean_sub}"
            try:
                resp = self._s3.get_object(Bucket=settings.s3_bucket, Key=key)
                return resp["Body"].read()
            except (BotoCoreError, ClientError):
                if not settings.s3_use_local_fallback:
                    return None

        base = settings.media_fixtures_dir.resolve()
        candidate = (base / asset_prefix / clean_sub).resolve()
        if not str(candidate).startswith(str(base)):
            return None
        if candidate.is_file():
            return candidate.read_bytes()
        return None


media_storage = MediaStorage()

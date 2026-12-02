from __future__ import annotations

import base64
import hashlib
import hmac
import json
import secrets
import time
from typing import Any

from .config import settings


def hash_password(password: str, salt: str | None = None) -> str:
    actual_salt = salt or secrets.token_hex(16)
    derived = hashlib.scrypt(
        password.encode("utf-8"),
        salt=actual_salt.encode("utf-8"),
        n=16384,
        r=8,
        p=1,
        dklen=32,
    )
    return f"{actual_salt}${base64.urlsafe_b64encode(derived).decode('ascii')}"


def verify_password(password: str, stored_hash: str) -> bool:
    try:
        salt, expected_b64 = stored_hash.split("$", 1)
    except ValueError:
        return False
    candidate = hash_password(password, salt=salt)
    return hmac.compare_digest(candidate, stored_hash)


def _b64_encode(data: bytes) -> str:
    return base64.urlsafe_b64encode(data).rstrip(b"=").decode("ascii")


def _b64_decode(data: str) -> bytes:
    padding = "=" * (-len(data) % 4)
    return base64.urlsafe_b64decode(data + padding)


def issue_access_token(account_id: str, territory: str, ttl_seconds: int | None = None) -> str:
    now = int(time.time())
    exp = now + (ttl_seconds or settings.access_token_ttl_seconds)
    payload = {"sub": account_id, "territory": territory, "iat": now, "exp": exp}
    header_b64 = _b64_encode(b'{"alg":"HS256","typ":"JWT"}')
    payload_b64 = _b64_encode(json.dumps(payload, separators=(",", ":")).encode("utf-8"))
    signing_input = f"{header_b64}.{payload_b64}".encode("ascii")
    sig = hmac.new(settings.jwt_secret.encode("utf-8"), signing_input, hashlib.sha256).digest()
    return f"{header_b64}.{payload_b64}.{_b64_encode(sig)}"


def verify_access_token(token: str) -> dict[str, Any] | None:
    try:
        header_b64, payload_b64, sig_b64 = token.split(".", 2)
    except ValueError:
        return None
    signing_input = f"{header_b64}.{payload_b64}".encode("ascii")
    expected_sig = hmac.new(settings.jwt_secret.encode("utf-8"), signing_input, hashlib.sha256).digest()
    try:
        actual_sig = _b64_decode(sig_b64)
    except Exception:
        return None
    if not hmac.compare_digest(expected_sig, actual_sig):
        return None
    try:
        payload = json.loads(_b64_decode(payload_b64).decode("utf-8"))
    except Exception:
        return None
    if int(payload.get("exp", 0)) < int(time.time()):
        return None
    return payload


def sign_media_token(session_id: str, asset_id: str, expires_epoch: int) -> str:
    msg = f"{session_id}:{asset_id}:{expires_epoch}".encode("utf-8")
    sig = hmac.new(settings.signing_secret.encode("utf-8"), msg, hashlib.sha256).digest()
    return _b64_encode(sig)


def verify_media_token(session_id: str, asset_id: str, expires_epoch: int, token: str) -> bool:
    if expires_epoch < int(time.time()):
        return False
    expected = sign_media_token(session_id, asset_id, expires_epoch)
    return hmac.compare_digest(expected, token)

from __future__ import annotations

import json
import subprocess
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Optional


@dataclass
class PipelineResult:
    stage: str
    validation_state: str
    duration_seconds: float
    width: int
    height: int
    codec_summary: str
    renditions: list[dict]


def inspect_media(source_path: Path) -> dict:
    """Run ffprobe to inspect actual media streams and duration."""
    res = subprocess.run(
        [
            "ffprobe", "-v", "quiet", "-print_format", "json",
            "-show_format", "-show_streams", str(source_path),
        ],
        capture_output=True,
        text=True,
        check=True,
    )
    return json.loads(res.stdout)


def validate_and_package_vod(
    source_path: Path,
    output_dir: Path,
) -> PipelineResult:
    """Execute Upload -> inspect -> validate -> transcode -> package -> verify -> publish-ready."""
    probe = inspect_media(source_path)
    video_stream = next((s for s in probe.get("streams", []) if s.get("codec_type") == "video"), None)
    audio_stream = next((s for s in probe.get("streams", []) if s.get("codec_type") == "audio"), None)
    if not video_stream:
        raise ValueError("Source asset missing required video stream")

    duration = float(probe.get("format", {}).get("duration", 0.0))
    if duration <= 0:
        raise ValueError("Source asset duration must be positive")

    width = int(video_stream.get("width", 1280))
    height = int(video_stream.get("height", 720))
    codec_summary = f"{video_stream.get('codec_name', 'h264')}/{(audio_stream or {}).get('codec_name', 'aac')}"

    output_dir.mkdir(parents=True, exist_ok=True)
    renditions_spec = [
        ("720p", 1280, 720, "1200k", 1500000),
        ("480p", 854, 480, "650k", 850000),
        ("360p", 640, 360, "350k", 480000),
    ]
    master_lines = ["#EXTM3U", "#EXT-X-VERSION:3", "#EXT-X-INDEPENDENT-SEGMENTS"]
    packaged = []

    for label, w, h, bitrate, bw in renditions_spec:
        if h > height and label != "360p":
            continue
        r_dir = output_dir / label
        r_dir.mkdir(parents=True, exist_ok=True)
        playlist_path = r_dir / "playlist.m3u8"
        subprocess.run(
            [
                "ffmpeg", "-y", "-i", str(source_path),
                "-vf", f"scale={w}:{h}:flags=lanczos",
                "-c:v", "libx264", "-preset", "veryfast", "-profile:v", "main",
                "-b:v", bitrate, "-maxrate", bitrate, "-bufsize", bitrate,
                "-g", "48", "-keyint_min", "48", "-sc_threshold", "0",
                "-c:a", "aac", "-b:a", "96k", "-ac", "2",
                "-hls_time", "4",
                "-hls_playlist_type", "vod",
                "-hls_flags", "independent_segments",
                "-hls_segment_filename", str(r_dir / "seg_%03d.ts"),
                str(playlist_path),
            ],
            capture_output=True,
            text=True,
            check=True,
        )
        master_lines.append(
            f'#EXT-X-STREAM-INF:BANDWIDTH={bw},RESOLUTION={w}x{h},CODECS="avc1.4d401f,mp4a.40.2"'
        )
        master_lines.append(f"{label}/playlist.m3u8")
        packaged.append({"label": label, "width": w, "height": h, "bitrate_bps": bw})

    (output_dir / "master.m3u8").write_text("\n".join(master_lines) + "\n", encoding="utf-8")

    # Verify packaged playlist is non-empty and readable
    if not (output_dir / "master.m3u8").is_file() or not packaged:
        raise RuntimeError("HLS packaging verification failed")

    return PipelineResult(
        stage="publish-ready",
        validation_state="verified",
        duration_seconds=round(duration, 2),
        width=width,
        height=height,
        codec_summary=codec_summary,
        renditions=packaged,
    )


def build_continuous_live_playlist(
    static_playlist_text: str,
    segment_base_url: str,
    token_qs: str,
    now_utc: Optional[datetime] = None,
) -> str:
    """Generate a continuous sliding-window HLS live playlist from loopable segments.

    Advances #EXT-X-MEDIA-SEQUENCE and #EXT-X-PROGRAM-DATE-TIME based on UTC wall clock
    so ExoPlayer treats the Demo live channel as an authentic continuous live stream.
    """
    now = now_utc or datetime.now(timezone.utc)
    lines = static_playlist_text.splitlines()
    segments: list[tuple[str, str]] = []
    pending_inf: Optional[str] = None
    target_duration = 4

    for ln in lines:
        if ln.startswith("#EXT-X-TARGETDURATION:"):
            try:
                target_duration = int(ln.split(":", 1)[1])
            except ValueError:
                target_duration = 4
        elif ln.startswith("#EXTINF:"):
            pending_inf = ln
        elif ln and not ln.startswith("#") and pending_inf is not None:
            segments.append((pending_inf, ln.strip()))
            pending_inf = None

    if not segments:
        return static_playlist_text

    epoch_sec = int(now.timestamp())
    seq = epoch_sec // target_duration
    window_size = min(4, len(segments))
    out = [
        "#EXTM3U",
        "#EXT-X-VERSION:3",
        f"#EXT-X-TARGETDURATION:{target_duration}",
        f"#EXT-X-MEDIA-SEQUENCE:{seq}",
        "#EXT-X-INDEPENDENT-SEGMENTS",
    ]
    for offset in range(window_size):
        slot_seq = seq + offset
        seg_idx = slot_seq % len(segments)
        inf, seg_name = segments[seg_idx]
        if seg_idx == 0 and offset > 0:
            out.append("#EXT-X-DISCONTINUITY")
        slot_time = datetime.fromtimestamp(slot_seq * target_duration, tz=timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")
        out.append(f"#EXT-X-PROGRAM-DATE-TIME:{slot_time}")
        out.append(inf)
        out.append(f"{segment_base_url.rstrip('/')}/{seg_name}?{token_qs}")
    return "\n".join(out) + "\n"

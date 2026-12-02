#!/usr/bin/env python3
"""Generate genuine multi-rendition HLS streams and WebVTT captions using FFmpeg.

Outputs real H.264/AAC MPEG-TS segments + HLS master/variant playlists + WebVTT captions
into backend/media_fixtures/hls/ and copies compact bundles into app/src/main/assets/media/.
"""
from __future__ import annotations

import json
import shutil
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DRAWABLE_DIR = ROOT / "app" / "src" / "main" / "res" / "drawable"
OUT_DIR = Path(__file__).resolve().parent / "hls"
ANDROID_ASSETS_DIR = ROOT / "app" / "src" / "main" / "assets" / "media"

CLIPS = [
    {
        "id": "after_the_rain_s1e1",
        "title": "The Arrival",
        "programme": "After the Rain",
        "image": DRAWABLE_DIR / "img_after_the_rain.jpg",
        "duration": 24,
        "freq_a": 220,
        "freq_b": 277,
        "cues": [
            (0.5, 4.0, "[Soft Manchester rain and distant tram bell]"),
            (4.5, 9.5, "Nadia: You weren't supposed to come back to Piccadilly."),
            (10.0, 15.5, "Callum: Neither were you. Look what the storm uncovered."),
            (16.0, 22.5, "Nadia: Then we start from Deansgate before midnight."),
        ],
    },
    {
        "id": "after_the_rain_s1e2",
        "title": "Crossed Paths",
        "programme": "After the Rain",
        "image": DRAWABLE_DIR / "img_manchester_viaduct.jpg",
        "duration": 24,
        "freq_a": 246,
        "freq_b": 311,
        "cues": [
            (0.5, 4.0, "[Train rumbles across Castlefield viaduct]"),
            (4.5, 10.0, "Callum: The canal lock logs were altered three weeks ago."),
            (10.5, 16.5, "Nadia: Someone knew the archive flooded in October."),
            (17.0, 22.5, "Callum: Meet me beneath the third arch at dawn."),
        ],
    },
    {
        "id": "the_harbour_s1e1",
        "title": "Low Tide",
        "programme": "The Harbour",
        "image": DRAWABLE_DIR / "img_the_harbour.jpg",
        "duration": 20,
        "freq_a": 196,
        "freq_b": 247,
        "cues": [
            (0.5, 5.0, "[Atlantic swell crashing against St. Jude headland]"),
            (5.5, 11.5, "Harbourmaster: The beacon went dark at 02:14 UTC."),
            (12.0, 18.5, "DC Reid: And nobody logged the pilot boat leaving port?"),
        ],
    },
    {
        "id": "flatmates_s1e1",
        "title": "Spare Key",
        "programme": "Flatmates",
        "image": DRAWABLE_DIR / "img_flatmates.jpg",
        "duration": 20,
        "freq_a": 293,
        "freq_b": 370,
        "cues": [
            (0.5, 5.0, "[Kettle whistling, laughter in Ancoats flat]"),
            (5.5, 11.5, "Maya: Did anyone invite a fourth tenant or just his sourdough starter?"),
            (12.0, 18.5, "Dev: Technically the landlord said 'creative co-living'."),
        ],
    },
    {
        "id": "demo_live_ch1",
        "title": "VX1 Demo Live Stream",
        "programme": "Demo live",
        "image": DRAWABLE_DIR / "img_after_the_rain.jpg",
        "duration": 24,
        "freq_a": 261,
        "freq_b": 329,
        "is_live": True,
        "cues": [
            (0.5, 6.0, "[VX1 Demo Live — Continuous Showcase Feed]"),
            (6.5, 14.0, "Announcer: Coming up next on VX1: The Harbour at 21:00."),
            (14.5, 22.5, "[Test interstitial banner — Authorised synthetic media]"),
        ],
    },
]


def fmt_vtt(sec: float) -> str:
    hrs = int(sec // 3600)
    mins = int((sec % 3600) // 60)
    secs = sec % 60
    return f"{hrs:02d}:{mins:02d}:{secs:06.3f}"


def write_vtt(path: Path, cues: list[tuple[float, float, str]]) -> None:
    lines = ["WEBVTT", ""]
    for idx, (start, end, text) in enumerate(cues, start=1):
        lines.append(str(idx))
        lines.append(f"{fmt_vtt(start)} --> {fmt_vtt(end)}")
        lines.append(text)
        lines.append("")
    path.write_text("\n".join(lines), encoding="utf-8")


def run(cmd: list[str]) -> str:
    res = subprocess.run(cmd, capture_output=True, text=True)
    if res.returncode != 0:
        raise RuntimeError(f"Command failed ({res.returncode}): {' '.join(cmd)}\nSTDERR:\n{res.stderr}")
    return res.stdout


def build_clip(clip: dict) -> dict:
    clip_dir = OUT_DIR / clip["id"]
    if clip_dir.exists():
        shutil.rmtree(clip_dir)
    clip_dir.mkdir(parents=True, exist_ok=True)

    dur = clip["duration"]
    img = clip["image"]
    is_live = clip.get("is_live", False)

    # Create base MP4 source from still artwork + subtle brightness pulse + dual-tone ambient audio
    source_mp4 = clip_dir / "source.mp4"
    filter_complex = (
        "[0:v]scale=1280:720:force_original_aspect_ratio=increase,crop=1280:720,"
        "eq=brightness='0.02*sin(2*PI*t/6)':eval=frame,format=yuv420p[v];"
        f"[1:a][2:a]amix=inputs=2:duration=shortest,volume=0.07,afade=t=in:d=1,afade=t=out:st={dur-1}:d=1[a]"
    )
    run([
        "ffmpeg", "-y",
        "-loop", "1", "-framerate", "24", "-t", str(dur), "-i", str(img),
        "-f", "lavfi", "-t", str(dur), "-i", f"sine=frequency={clip['freq_a']}:sample_rate=48000",
        "-f", "lavfi", "-t", str(dur), "-i", f"sine=frequency={clip['freq_b']}:sample_rate=48000",
        "-filter_complex", filter_complex,
        "-map", "[v]", "-map", "[a]",
        "-c:v", "libx264", "-preset", "veryfast", "-g", "48", "-keyint_min", "48", "-sc_threshold", "0",
        "-c:a", "aac", "-b:a", "128k", "-ac", "2",
        str(source_mp4),
    ])

    # Inspect source via ffprobe
    probe_json = json.loads(run([
        "ffprobe", "-v", "quiet", "-print_format", "json", "-show_format", "-show_streams", str(source_mp4)
    ]))

    # Package 3 adaptive HLS renditions (720p, 480p, 360p) + subtitles
    renditions = [
        ("720p", "1280x720", "1200k", 1500000),
        ("480p", "854x480", "650k", 850000),
        ("360p", "640x360", "350k", 480000),
    ]
    master_lines = [
        "#EXTM3U",
        "#EXT-X-VERSION:3",
        "#EXT-X-INDEPENDENT-SEGMENTS",
    ]
    for name, res, bitrate, bw in renditions:
        r_dir = clip_dir / name
        r_dir.mkdir(parents=True, exist_ok=True)
        seg_pattern = str(r_dir / "seg_%03d.ts")
        playlist_path = r_dir / "playlist.m3u8"
        cmd = [
            "ffmpeg", "-y", "-i", str(source_mp4),
            "-vf", f"scale={res}:flags=lanczos",
            "-c:v", "libx264", "-preset", "veryfast", "-profile:v", "main",
            "-b:v", bitrate, "-maxrate", bitrate, "-bufsize", bitrate,
            "-g", "48", "-keyint_min", "48", "-sc_threshold", "0",
            "-c:a", "aac", "-b:a", "96k", "-ac", "2",
            "-hls_time", "4",
            "-hls_playlist_type", "vod",
            "-hls_flags", "independent_segments",
            "-hls_segment_filename", seg_pattern,
            str(playlist_path),
        ]
        run(cmd)
        if is_live:
            # Add program-date-time markers to simulate live manifest structure
            text = playlist_path.read_text(encoding="utf-8").splitlines()
            updated = []
            for ln in text:
                updated.append(ln)
                if ln.startswith("#EXT-X-MEDIA-SEQUENCE"):
                    updated.append("#EXT-X-PROGRAM-DATE-TIME:2026-12-01T20:40:00Z")
            playlist_path.write_text("\n".join(updated) + "\n", encoding="utf-8")
        w, h = res.split("x")
        master_lines.append(
            f'#EXT-X-STREAM-INF:BANDWIDTH={bw},RESOLUTION={w}x{h},CODECS="avc1.4d401f,mp4a.40.2"'
        )
        master_lines.append(f"{name}/playlist.m3u8")

    (clip_dir / "master.m3u8").write_text("\n".join(master_lines) + "\n", encoding="utf-8")
    write_vtt(clip_dir / "captions_en.vtt", clip["cues"])

    # Remove intermediate source.mp4 to keep repo compact while preserving HLS + probe metadata
    source_mp4.unlink()

    actual_dur = float(probe_json["format"]["duration"])
    meta = {
        "id": clip["id"],
        "duration_seconds": round(actual_dur, 2),
        "renditions": [r[0] for r in renditions],
        "captions": "captions_en.vtt",
        "master_playlist": "master.m3u8",
    }
    (clip_dir / "metadata.json").write_text(json.dumps(meta, indent=2), encoding="utf-8")
    return meta


def main() -> None:
    OUT_DIR.mkdir(parents=True, exist_ok=True)
    results = []
    for clip in CLIPS:
        print(f"Generating HLS renditions for {clip['id']}...")
        results.append(build_clip(clip))

    manifest_path = OUT_DIR / "fixtures_manifest.json"
    manifest_path.write_text(json.dumps(results, indent=2), encoding="utf-8")

    # Sync compact HLS fixtures into Android assets for offline/standalone emulator playback
    if ANDROID_ASSETS_DIR.exists():
        shutil.rmtree(ANDROID_ASSETS_DIR)
    shutil.copytree(OUT_DIR, ANDROID_ASSETS_DIR)
    print(f"Generated {len(results)} HLS streams and synced to {ANDROID_ASSETS_DIR}")


if __name__ == "__main__":
    main()

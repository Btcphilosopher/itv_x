# Media Fixtures & Provenance

All streaming fixtures in `backend/media_fixtures/hls/` and `app/src/main/assets/media/` are **original synthetic test media** generated directly in this repository using `generate_fixtures.py` with `ffmpeg` and original key art generated for this concept app.

## Label & Notice Policy
- No external commercial broadcasts, ITV programmes, or copyrighted video feeds are used.
- All test footage plays from genuine multi-rendition HLS streams (`720p`, `480p`, `360p` MPEG-TS segments + `#EXT-X-INDEPENDENT-SEGMENTS`) with real `WebVTT` (`captions_en.vtt`) caption tracks.
- When test footage uses animated atmospheric stills derived from programme artwork, the Player UI labels the stream as `"Authorised test footage · Multi-rendition HLS"`.

## Fixture Inventory
1. `after_the_rain_s1e1` — *After the Rain: S1 E1 The Arrival* (`24s` test reel representing `46 min` catalogue metadata; `720p/480p/360p` + `captions_en.vtt`, intro marker `0s–4s`)
2. `after_the_rain_s1e2` — *After the Rain: S1 E2 Crossed Paths* (`24s` test reel; `720p/480p/360p` + `captions_en.vtt`)
3. `the_harbour_s1e1` — *The Harbour: S1 E1 Low Tide* (`20s` test reel; `720p/480p/360p` + `captions_en.vtt`)
4. `flatmates_s1e1` — *Flatmates: S1 E1 Spare Key* (`20s` test reel; `720p/480p/360p` + `captions_en.vtt`)
5. `demo_live_ch1` — *VX1 Demo Live* (`24s` continuous HLS live loop with `#EXT-X-PROGRAM-DATE-TIME`; `720p/480p/360p` + `captions_en.vtt`)

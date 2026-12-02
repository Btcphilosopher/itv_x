from __future__ import annotations

from datetime import datetime, timedelta, timezone
from sqlalchemy import select
from sqlalchemy.orm import Session

from .config import settings
from .models import (
    Account,
    AdCue,
    ArtworkAsset,
    AudioTrack,
    AvailabilityRule,
    BrandConfig,
    BroadcastSchedule,
    CaptionTrack,
    Channel,
    Episode,
    Film,
    Season,
    Series,
    SourceAsset,
    StreamingRendition,
    SubscriptionPlan,
    UserProfile,
    UserSubscription,
    WatchProgress,
    WatchlistItem,
)
from .security import hash_password


def seed_database(db: Session) -> None:
    if db.execute(select(Series)).scalars().first() is not None:
        return

    now = datetime.now(timezone.utc)

    db.add(
        BrandConfig(
            id=1,
            wordmark_prefix=settings.brand_prefix,
            wordmark_suffix=settings.brand_suffix,
            accent_hex="#DFFF24",
            concept_notice=settings.brand_notice,
        )
    )

    # Plans & Ad cues
    free_plan = SubscriptionPlan(
        id="plan_free", name="Free Ad-Supported", tier="free", price_pence_monthly=0, ad_free=False
    )
    prem_plan = SubscriptionPlan(
        id="plan_premium", name="VistaX Premium Sandbox", tier="premium", price_pence_monthly=599, ad_free=True
    )
    db.add_all([free_plan, prem_plan])
    db.add(AdCue(id="ad_test_1", label="Test Advert · Manchester Arts Showcase (Demo)", duration_seconds=5, is_test_advert=True))

    # Demo Account & 3 Isolated Profiles
    acc = Account(
        id="acc_demo",
        email="nadia@vistax.demo",
        password_hash=hash_password("vistax-demo-pass"),
        territory="GB",
        recovery_code_hash=hash_password("123456"),
        is_active=True,
    )
    db.add(acc)
    db.add(
        UserSubscription(
            id="sub_demo",
            account_id="acc_demo",
            plan_id="plan_free",
            status="active",
            is_sandbox=True,
        )
    )

    p1 = UserProfile(
        id="p1",
        account_id="acc_demo",
        name="Nadia",
        is_kids=False,
        avatar_color="#DFFF24",
        preferred_genres="Drama,Mystery",
        personalization_enabled=True,
        timezone_id="Europe/London",
    )
    p2 = UserProfile(
        id="p2",
        account_id="acc_demo",
        name="Callum",
        is_kids=False,
        avatar_color="#7B61FF",
        preferred_genres="Comedy,Documentary",
        personalization_enabled=True,
        timezone_id="Europe/London",
    )
    p3 = UserProfile(
        id="p3",
        account_id="acc_demo",
        name="Family Lounge",
        is_kids=True,
        avatar_color="#FF61B0",
        preferred_genres="Factual,Comedy",
        personalization_enabled=True,
        timezone_id="Europe/London",
    )
    db.add_all([p1, p2, p3])

    # Source Assets (matching actual generated FFmpeg HLS fixtures)
    assets_spec = [
        ("asset_atr_e1", "after_the_rain_s1e1", "vod", 24.0),
        ("asset_atr_e2", "after_the_rain_s1e2", "vod", 24.0),
        ("asset_harbour_e1", "the_harbour_s1e1", "vod", 20.0),
        ("asset_flatmates_e1", "flatmates_s1e1", "vod", 20.0),
        ("asset_demo_live", "demo_live_ch1", "live", 24.0),
    ]
    for aid, prefix, mtype, dur in assets_spec:
        db.add(
            SourceAsset(
                id=aid,
                filename=f"{prefix}.mp4",
                media_type=mtype,
                pipeline_stage="publish-ready",
                validation_state="verified",
                duration_seconds=dur,
                width=1280,
                height=720,
                codec_summary="h264/aac",
                s3_prefix=prefix,
                provenance_label="Authorised synthetic test footage · Multi-rendition HLS",
                is_test_footage=True,
            )
        )
        for lbl, w, h, bw in [("720p", 1280, 720, 1500000), ("480p", 854, 480, 850000), ("360p", 640, 360, 480000)]:
            db.add(
                StreamingRendition(
                    id=f"{aid}_{lbl}",
                    source_asset_id=aid,
                    label=lbl,
                    width=w,
                    height=h,
                    bitrate_bps=bw,
                    playlist_key=f"{prefix}/{lbl}/playlist.m3u8",
                )
            )
        db.add(
            CaptionTrack(
                id=f"{aid}_cc_en",
                source_asset_id=aid,
                language="en",
                label="English (CC)",
                format="text/vtt",
                track_key=f"{prefix}/captions_en.vtt",
            )
        )
        db.add(
            AudioTrack(
                id=f"{aid}_aud_en",
                source_asset_id=aid,
                language="en",
                label="English Stereo",
                channels=2,
                codec="mp4a.40.2",
            )
        )

    # 10 Fictional Programmes
    programmes = [
        ("after_the_rain", "After the Rain", "One city. A thousand untold stories.",
         "A chance encounter on a rain-soaked Manchester street pulls two strangers into each other's lives, and old wounds begin to resurface.",
         "Drama", "NEW ORIGINAL DRAMA", "Picked for You,Manchester & Northern Stories,Recently Added", False, True, 1, 6, "img_after_the_rain"),
        ("the_harbour", "The Harbour", "Every tide brings a secret ashore.",
         "When a remote Cornish cliffside beacon goes dark, a harbourmaster and detective uncover decades of buried maritime secrets.",
         "Mystery", "CRIME & THRILLER", "Picked for You,Coastal Mysteries", False, True, 2, 4, "img_the_harbour"),
        ("flatmates", "Flatmates", "Four rooms. Zero boundaries.",
         "Warm comedy-drama about friends sharing a chaotic red-brick Ancoats flat while navigating careers and questionable sourdough starters.",
         "Comedy", "COMEDY HITS", "Picked for You,Manchester & Northern Stories", True, False, 3, 6, "img_flatmates"),
        ("a_taste_of_home", "A Taste of Home", "Recipes carried across generations.",
         "Chef-led documentary celebrating family kitchens and regional heritage dishes across northern market towns.",
         "Documentary", "FACTUAL", "Recently Added,Warm & Uplifting", True, False, 4, 8, "img_manchester_viaduct"),
        ("wild_after_dark", "Wild After Dark", "Britain's hidden nocturnal world.",
         "Thermal and low-light wildlife series tracking foxes, owls, and badgers navigating cities and moorlands after midnight.",
         "Factual", "NATURAL WORLD", "Picked for You,Recently Added", True, True, 5, 3, "img_the_harbour"),
        ("canal_street_noir", "Canal Street Noir", "Neon reflections hide cold trails.",
         "A late-night radio host in Manchester receives anonymous recordings pointing to an unsolved 1998 disappearance.",
         "Mystery", "THRILLER", "Manchester & Northern Stories", False, False, 6, 4, "img_manchester_viaduct"),
        ("pennine_rescue", "Pennine Rescue", "Above the clouds, every minute counts.",
         "Observational documentary following volunteer mountain rescue crews across the wintry Peak District and Pennine ridges.",
         "Factual", "REAL LIFE", "Recently Added", True, False, 7, 6, "img_the_harbour"),
        ("northern_beats", "Northern Beats", "From cellar clubs to festival mainstages.",
         "Four-part music documentary charting independent electronic and indie collectives born in northern rehearsal rooms.",
         "Documentary", "MUSIC & ARTS", "Manchester & Northern Stories", True, False, 8, 4, "img_flatmates"),
        ("the_night_shift", "The Night Shift", "Who keeps the city moving while it sleeps?",
         "Ensemble hospital and tram-depot drama following essential night workers across Greater Manchester.",
         "Drama", "ORIGINAL DRAMA", "Picked for You,Manchester & Northern Stories", False, False, 9, 5, "img_after_the_rain"),
        ("milltown", "Milltown", "Brick, steam, and ambition.",
         "Period family saga set in a 1920s Lancashire textile town facing rapid social and industrial change.",
         "Drama", "PERIOD DRAMA", "Recently Added", True, False, 10, 6, "img_manchester_viaduct"),
    ]

    for pid, title, tagline, synopsis, genre, badge, cols, kids_ok, feat, rank, total_eps, art in programmes:
        db.add(
            Series(
                id=pid,
                title=title,
                tagline=tagline,
                synopsis=synopsis,
                genre=genre,
                badge=badge,
                collections_csv=cols,
                is_kids_eligible=kids_ok,
                is_featured=feat,
                featured_rank=rank,
                total_episodes=total_eps,
                publish_state="published",
            )
        )
        db.add(ArtworkAsset(id=f"art_{pid}", entity_type="series", entity_id=pid, role="hero", resource_key=art))

    # Seasons & Episodes
    db.add(Season(id="atr_s1", series_id="after_the_rain", season_number=1, title="Series 1"))
    db.add(Season(id="atr_s2", series_id="after_the_rain", season_number=2, title="Series 2 (Preview)"))

    atr_eps = [
        ("after_the_rain_s1e1", "atr_s1", 1, "1. The Arrival",
         "When a chance encounter on a rain-soaked Manchester street pulls two strangers into each other's lives, old wounds begin to resurface.",
         46, 24.0, 0.5, 4.5, "asset_atr_e1", "published", True, None, False),
        ("after_the_rain_s1e2", "atr_s1", 2, "2. Crossed Paths",
         "The Castlefield canal lock logs reveal conflicting timelines as Nadia searches for answers behind the storm.",
         48, 24.0, None, None, "asset_atr_e2", "published", True, None, False),
        ("after_the_rain_s1e3", "atr_s1", 3, "3. What Remains",
         "Trust frays in the Northern Quarter safehouse as an archive ledger points back to Deansgate.",
         45, 24.0, None, None, "asset_atr_e1", "published", True, None, False),
        ("after_the_rain_s1e4", "atr_s1", 4, "4. Signal Lost",
         "A city-wide power cut forces unlikely allies to share what they hid on the night of the flood.",
         47, 24.0, None, None, "asset_atr_e2", "published", False, "Rights window expired on 30 Nov (Demo expired state)", False),
        ("after_the_rain_s1e5", "atr_s1", 5, "5. Northern Quarter",
         "Early premiere preview available with VistaX Premium Sandbox entitlement.",
         46, 24.0, None, None, "asset_atr_e1", "published", True, None, True),
        ("after_the_rain_s2e1", "atr_s2", 1, "1. Second Storm",
         "Upcoming Series 2 premiere — media ingest pending.",
         48, 0.0, None, None, None, "scheduled", False, "Coming soon · Media not yet published", False),
    ]
    for eid, sid, num, title, syn, ed_min, act_sec, i_start, i_end, aid, pstate, avail, unavail_msg, prem in atr_eps:
        db.add(
            Episode(
                id=eid, series_id="after_the_rain", season_id=sid, episode_number=num,
                title=title, synopsis=syn, editorial_duration_minutes=ed_min,
                actual_duration_seconds=act_sec, intro_start_seconds=i_start, intro_end_seconds=i_end,
                source_asset_id=aid, publish_state=pstate,
            )
        )
        if not avail or prem:
            db.add(
                AvailabilityRule(
                    id=f"rule_{eid}", target_type="episode", target_id=eid,
                    allowed_territories="GB,IE", requires_premium=prem,
                    is_available=avail, unavailable_reason=unavail_msg,
                    window_end_utc=(now - timedelta(days=1)) if "expired" in (unavail_msg or "").lower() else None,
                )
            )

    # Seed episodes for remaining 9 series
    other_eps = [
        ("the_harbour", "1. Low Tide", 50, 20.0, "asset_harbour_e1", "The cliffside beacon goes dark just as an unlisted vessel clears the headland."),
        ("flatmates", "1. Spare Key", 28, 20.0, "asset_flatmates_e1", "Maya discovers a spare key that opens every flat on the third floor."),
        ("a_taste_of_home", "1. Lancashire Hotpot", 44, 24.0, "asset_atr_e2", "Tracing culinary heritage from Bolton market stalls to family kitchens."),
        ("wild_after_dark", "1. City Shadows", 50, 20.0, "asset_harbour_e1", "Urban foxes and nocturnal owls across Manchester's canal basins after midnight."),
        ("canal_street_noir", "1. Late Broadcast", 45, 24.0, "asset_atr_e2", "An anonymous tape arrives at the studio desk at 01:15."),
        ("pennine_rescue", "1. Whiteout Ridge", 46, 20.0, "asset_harbour_e1", "Mountain rescue teams respond to a beacon on Kinder Scout."),
        ("northern_beats", "1. Subterranean", 42, 20.0, "asset_flatmates_e1", "Inside the basement studios shaping the northern electronic sound."),
        ("the_night_shift", "1. First Tram", 48, 24.0, "asset_atr_e1", "Midnight maintenance crews prepare the city's Metrolink lines before dawn."),
        ("milltown", "1. Loom & Ledger", 52, 24.0, "asset_atr_e2", "A family mill faces a make-or-break textile contract in 1924."),
    ]
    for idx, (pid, etitle, ed_min, act_sec, aid, esyn) in enumerate(other_eps, start=1):
        s_id = f"{pid}_s1"
        e_id = f"{pid}_s1e1"
        db.add(Season(id=s_id, series_id=pid, season_number=1, title="Series 1"))
        db.add(
            Episode(
                id=e_id, series_id=pid, season_id=s_id, episode_number=1,
                title=etitle, synopsis=esyn, editorial_duration_minutes=ed_min,
                actual_duration_seconds=act_sec, source_asset_id=aid, publish_state="published",
            )
        )

    # Seed Films
    db.add_all([
        Film(
            id="film_last_ferry", title="The Last Ferry",
            synopsis="Two strangers share the final night crossing from Holyhead in heavy fog.",
            genre="Drama", release_year=2026, actual_duration_seconds=20.0, source_asset_id="asset_harbour_e1",
        ),
        Film(
            id="film_midnight_tram", title="Midnight Tram",
            synopsis="One night across Manchester's Metrolink network told in real time.",
            genre="Mystery", release_year=2026, actual_duration_seconds=24.0, source_asset_id="asset_atr_e1",
        ),
    ])

    # Seed 4 Demo Live Channels & UTC Broadcast Schedules
    channels_data = [
        ("vx1", "VX1", "VX1", "After the Rain", "S1 E1 · The Arrival", "The Harbour · S1 E1", 0),
        ("vx2", "VX2", "VX2", "Flatmates", "S1 E1 · Spare Key", "Northern Beats · S1 E1", 0),
        ("vx3", "VX3", "VX3", "Milltown", "S1 E1 · Loom & Ledger", "Canal Street Noir · S1 E1", 1800),
        ("vx4", "VX4", "VX4", "Wild After Dark", "S1 E1 · City Shadows", "Pennine Rescue · S1 E1", 0),
    ]
    base_hour = now.replace(minute=0, second=0, microsecond=0)
    for cid, callsign, name, now_prog, now_ep, next_prog, catchup_sec in channels_data:
        db.add(
            Channel(
                id=cid, callsign=callsign, display_name=name, badge="Demo live",
                is_demo_live=True, catchup_window_seconds=catchup_sec,
                health_state="healthy", source_asset_id="asset_demo_live",
            )
        )
        db.add_all([
            BroadcastSchedule(
                id=f"sch_{cid}_now", channel_id=cid, programme_title=now_prog,
                episode_label=now_ep, start_utc=base_hour, end_utc=base_hour + timedelta(hours=1),
                restart_enabled=catchup_sec > 0,
            ),
            BroadcastSchedule(
                id=f"sch_{cid}_next", channel_id=cid, programme_title=next_prog,
                episode_label="Upcoming", start_utc=base_hour + timedelta(hours=1),
                end_utc=base_hour + timedelta(hours=2), restart_enabled=False,
            ),
        ])

    # Seed profile-isolated watchlists & history (Nadia has history; Callum & Family have clean/separate data)
    db.add_all([
        WatchlistItem(profile_id="p1", programme_id="after_the_rain"),
        WatchlistItem(profile_id="p1", programme_id="the_harbour"),
        WatchlistItem(profile_id="p2", programme_id="flatmates"),
    ])
    db.add_all([
        WatchProgress(
            profile_id="p1", episode_id="the_harbour_s1e1", playback_session_id="seed_s1",
            position_seconds=12.0, duration_seconds=20.0, accumulated_watch_seconds=12.0,
            update_sequence=3, observed_at=now - timedelta(hours=2), completion_state="in_progress",
        ),
        WatchProgress(
            profile_id="p1", episode_id="flatmates_s1e1", playback_session_id="seed_s2",
            position_seconds=7.0, duration_seconds=20.0, accumulated_watch_seconds=7.0,
            update_sequence=2, observed_at=now - timedelta(hours=5), completion_state="in_progress",
        ),
    ])
    db.commit()

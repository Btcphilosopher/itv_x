package com.example.data.local

import com.example.data.model.AudioTrackInfo
import com.example.data.model.CaptionTrackInfo
import com.example.data.model.Channel
import com.example.data.model.Episode
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlaybackSession
import com.example.data.model.Programme
import com.example.data.model.RenditionInfo
import com.example.data.model.ScheduleSlot
import com.example.data.model.Season
import com.example.data.model.UserProfile
import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Authoritative seeded demonstration dataset & deterministic domain rules for standalone
 * offline/emulator execution when the FastAPI Docker stack is unreachable or Offline Mode is active.
 * Playback uses genuine FFmpeg-generated multi-rendition HLS streams & WebVTT captions bundled in assets/media/.
 */
object LocalDemoCatalog {
    val profiles = listOf(
        UserProfile(
            id = "p1",
            accountId = "acc_demo",
            name = "Nadia",
            isKids = false,
            avatarColor = "#DFFF24",
            preferredGenres = listOf("Drama", "Mystery"),
            personalizationEnabled = true,
            timezoneId = "Europe/London"
        ),
        UserProfile(
            id = "p2",
            accountId = "acc_demo",
            name = "Callum",
            isKids = false,
            avatarColor = "#7B61FF",
            preferredGenres = listOf("Comedy", "Documentary"),
            personalizationEnabled = true,
            timezoneId = "Europe/London"
        ),
        UserProfile(
            id = "p3",
            accountId = "acc_demo",
            name = "Family Lounge",
            isKids = true,
            avatarColor = "#FF61B0",
            preferredGenres = listOf("Factual", "Comedy"),
            personalizationEnabled = true,
            timezoneId = "Europe/London"
        )
    )

    private val defaultRenditions = listOf(
        RenditionInfo("720p", 1280, 720, 1500000),
        RenditionInfo("480p", 854, 480, 850000),
        RenditionInfo("360p", 640, 360, 480000)
    )
    private val defaultCaptions = listOf(CaptionTrackInfo("en", "English (CC)", "text/vtt"))
    private val defaultAudio = listOf(AudioTrackInfo("en", "English Stereo", 2, "mp4a.40.2"))

    val programmes: List<Programme> = buildProgrammes()

    private fun buildProgrammes(): List<Programme> {
        val atrS1Eps = listOf(
            Episode(
                id = "after_the_rain_s1e1",
                seriesId = "after_the_rain",
                seasonNumber = 1,
                episodeNumber = 1,
                title = "1. The Arrival",
                synopsis = "When a chance encounter on a rain-soaked Manchester street pulls two strangers into each other's lives, old wounds begin to resurface.",
                editorialDurationMinutes = 46,
                actualDurationSeconds = 24.0,
                introStartSeconds = 0.5,
                introEndSeconds = 4.5,
                thumbnailKey = "img_after_the_rain",
                assetKey = "after_the_rain_s1e1",
                isAvailable = true,
                renditions = defaultRenditions,
                captions = defaultCaptions,
                audioTracks = defaultAudio
            ),
            Episode(
                id = "after_the_rain_s1e2",
                seriesId = "after_the_rain",
                seasonNumber = 1,
                episodeNumber = 2,
                title = "2. Crossed Paths",
                synopsis = "The Castlefield canal lock logs reveal conflicting timelines as Nadia searches for answers behind the storm.",
                editorialDurationMinutes = 48,
                actualDurationSeconds = 24.0,
                thumbnailKey = "img_manchester_viaduct",
                assetKey = "after_the_rain_s1e2",
                isAvailable = true,
                renditions = defaultRenditions,
                captions = defaultCaptions,
                audioTracks = defaultAudio
            ),
            Episode(
                id = "after_the_rain_s1e3",
                seriesId = "after_the_rain",
                seasonNumber = 1,
                episodeNumber = 3,
                title = "3. What Remains",
                synopsis = "Trust frays in the Northern Quarter safehouse as an archive ledger points back to Deansgate.",
                editorialDurationMinutes = 45,
                actualDurationSeconds = 24.0,
                thumbnailKey = "img_after_the_rain",
                assetKey = "after_the_rain_s1e1",
                isAvailable = true,
                renditions = defaultRenditions,
                captions = defaultCaptions,
                audioTracks = defaultAudio
            ),
            Episode(
                id = "after_the_rain_s1e4",
                seriesId = "after_the_rain",
                seasonNumber = 1,
                episodeNumber = 4,
                title = "4. Signal Lost",
                synopsis = "A city-wide power cut forces unlikely allies to share what they hid on the night of the flood.",
                editorialDurationMinutes = 47,
                actualDurationSeconds = 24.0,
                thumbnailKey = "img_manchester_viaduct",
                assetKey = "after_the_rain_s1e2",
                isAvailable = false,
                unavailableReason = "Rights window expired on 30 Nov (Demo expired state)",
                renditions = defaultRenditions,
                captions = defaultCaptions,
                audioTracks = defaultAudio
            ),
            Episode(
                id = "after_the_rain_s1e5",
                seriesId = "after_the_rain",
                seasonNumber = 1,
                episodeNumber = 5,
                title = "5. Northern Quarter",
                synopsis = "Early premiere preview available with VistaX Premium Sandbox entitlement.",
                editorialDurationMinutes = 46,
                actualDurationSeconds = 24.0,
                thumbnailKey = "img_after_the_rain",
                assetKey = "after_the_rain_s1e1",
                isAvailable = true,
                requiresPremium = true,
                renditions = defaultRenditions,
                captions = defaultCaptions,
                audioTracks = defaultAudio
            )
        )
        val atrS2Eps = listOf(
            Episode(
                id = "after_the_rain_s2e1",
                seriesId = "after_the_rain",
                seasonNumber = 2,
                episodeNumber = 1,
                title = "1. Second Storm",
                synopsis = "Upcoming Series 2 premiere — media ingest pending.",
                editorialDurationMinutes = 48,
                actualDurationSeconds = 0.0,
                thumbnailKey = "img_after_the_rain",
                assetKey = "",
                isAvailable = false,
                unavailableReason = "Coming soon · Media not yet published"
            )
        )

        val atr = Programme(
            id = "after_the_rain",
            title = "After the Rain",
            tagline = "One city. A thousand untold stories.",
            synopsis = "A chance encounter changes everything on the streets of Manchester.",
            genre = "Drama",
            badge = "NEW ORIGINAL DRAMA",
            collections = listOf("Picked for You", "Manchester & Northern Stories", "Recently Added"),
            isKidsEligible = false,
            isFeatured = true,
            totalEpisodes = 6,
            heroImageKey = "img_after_the_rain",
            seasons = listOf(
                Season("atr_s1", 1, "Series 1", atrS1Eps),
                Season("atr_s2", 2, "Series 2 (Preview)", atrS2Eps)
            ),
            episodes = atrS1Eps + atrS2Eps
        )

        fun simpleSeries(
            id: String,
            title: String,
            tagline: String,
            synopsis: String,
            genre: String,
            badge: String,
            collections: List<String>,
            kidsEligible: Boolean,
            featured: Boolean,
            totalEps: Int,
            heroKey: String,
            epTitle: String,
            epMin: Int,
            assetKey: String,
            actualSec: Double,
            available: Boolean = true,
            unavailReason: String? = null
        ): Programme {
            val ep = Episode(
                id = "${id}_s1e1",
                seriesId = id,
                seasonNumber = 1,
                episodeNumber = 1,
                title = epTitle,
                synopsis = synopsis,
                editorialDurationMinutes = epMin,
                actualDurationSeconds = actualSec,
                thumbnailKey = heroKey,
                assetKey = assetKey,
                isAvailable = available,
                unavailableReason = unavailReason,
                renditions = defaultRenditions,
                captions = defaultCaptions,
                audioTracks = defaultAudio
            )
            return Programme(
                id = id,
                title = title,
                tagline = tagline,
                synopsis = synopsis,
                genre = genre,
                badge = badge,
                collections = collections,
                isKidsEligible = kidsEligible,
                isFeatured = featured,
                totalEpisodes = totalEps,
                heroImageKey = heroKey,
                isAvailable = available,
                unavailableReason = unavailReason,
                seasons = listOf(Season("${id}_s1", 1, "Series 1", listOf(ep))),
                episodes = listOf(ep)
            )
        }

        return listOf(
            atr,
            simpleSeries(
                "the_harbour", "The Harbour", "Every tide brings a secret ashore.",
                "When a remote cliffside beacon goes dark, a harbourmaster and detective uncover decades of buried maritime secrets.",
                "Mystery", "CRIME & THRILLER", listOf("Picked for You", "Coastal Mysteries"),
                kidsEligible = false, featured = true, totalEps = 4, heroKey = "img_the_harbour",
                epTitle = "1. Low Tide", epMin = 50, assetKey = "the_harbour_s1e1", actualSec = 20.0
            ),
            simpleSeries(
                "flatmates", "Flatmates", "Four rooms. Zero boundaries.",
                "Warm comedy-drama about friends sharing a chaotic red-brick Ancoats flat.",
                "Comedy", "COMEDY HITS", listOf("Picked for You", "Manchester & Northern Stories"),
                kidsEligible = true, featured = false, totalEps = 6, heroKey = "img_flatmates",
                epTitle = "1. Spare Key", epMin = 28, assetKey = "flatmates_s1e1", actualSec = 20.0
            ),
            simpleSeries(
                "a_taste_of_home", "A Taste of Home", "Recipes carried across generations.",
                "Chef-led documentary celebrating family kitchens and regional heritage dishes.",
                "Documentary", "FACTUAL", listOf("Recently Added", "Warm & Uplifting"),
                kidsEligible = true, featured = false, totalEps = 8, heroKey = "img_manchester_viaduct",
                epTitle = "1. Lancashire Hotpot", epMin = 44, assetKey = "after_the_rain_s1e2", actualSec = 24.0
            ),
            simpleSeries(
                "wild_after_dark", "Wild After Dark", "Britain's hidden nocturnal world.",
                "Low-light wildlife series tracking foxes, owls, and badgers across cities and moorlands after midnight.",
                "Factual", "NATURAL WORLD", listOf("Picked for You", "Recently Added"),
                kidsEligible = true, featured = true, totalEps = 3, heroKey = "img_the_harbour",
                epTitle = "1. City Shadows", epMin = 50, assetKey = "the_harbour_s1e1", actualSec = 20.0
            ),
            simpleSeries(
                "canal_street_noir", "Canal Street Noir", "Neon reflections hide cold trails.",
                "A late-night radio host in Manchester receives anonymous tapes pointing to a 1998 disappearance.",
                "Mystery", "THRILLER", listOf("Manchester & Northern Stories"),
                kidsEligible = false, featured = false, totalEps = 4, heroKey = "img_manchester_viaduct",
                epTitle = "1. Late Broadcast", epMin = 45, assetKey = "after_the_rain_s1e2", actualSec = 24.0
            ),
            simpleSeries(
                "pennine_rescue", "Pennine Rescue", "Above the clouds, every minute counts.",
                "Observational documentary following volunteer mountain rescue crews across the Peak District.",
                "Factual", "REAL LIFE", listOf("Recently Added"),
                kidsEligible = true, featured = false, totalEps = 6, heroKey = "img_the_harbour",
                epTitle = "1. Whiteout Ridge", epMin = 46, assetKey = "the_harbour_s1e1", actualSec = 20.0
            ),
            simpleSeries(
                "northern_beats", "Northern Beats", "From cellar clubs to mainstages.",
                "Music documentary charting independent electronic and indie collectives born in northern studios.",
                "Documentary", "MUSIC & ARTS", listOf("Manchester & Northern Stories"),
                kidsEligible = true, featured = false, totalEps = 4, heroKey = "img_flatmates",
                epTitle = "1. Subterranean", epMin = 42, assetKey = "flatmates_s1e1", actualSec = 20.0
            ),
            simpleSeries(
                "the_night_shift", "The Night Shift", "Who keeps the city moving while it sleeps?",
                "Ensemble tram-depot and hospital drama following essential night workers across Manchester.",
                "Drama", "ORIGINAL DRAMA", listOf("Picked for You", "Manchester & Northern Stories"),
                kidsEligible = false, featured = false, totalEps = 5, heroKey = "img_after_the_rain",
                epTitle = "1. First Tram", epMin = 48, assetKey = "after_the_rain_s1e1", actualSec = 24.0
            ),
            simpleSeries(
                "milltown", "Milltown", "Brick, steam, and ambition.",
                "Period family saga set in a 1920s Lancashire textile town facing rapid change.",
                "Drama", "PERIOD DRAMA", listOf("Recently Added"),
                kidsEligible = true, featured = false, totalEps = 6, heroKey = "img_manchester_viaduct",
                epTitle = "1. Loom & Ledger", epMin = 52, assetKey = "after_the_rain_s1e2", actualSec = 24.0,
                available = false, unavailReason = "Temporarily unavailable in current window"
            )
        )
    }

    fun buildChannels(): List<Channel> {
        val now = Instant.now().truncatedTo(ChronoUnit.HOURS)
        fun slot(id: String, title: String, ep: String, offsetHours: Long, restart: Boolean, isNow: Boolean): ScheduleSlot {
            val s = now.plus(offsetHours, ChronoUnit.HOURS)
            val e = s.plus(1, ChronoUnit.HOURS)
            return ScheduleSlot(id, title, ep, s.toString(), e.toString(), restart, isNow)
        }
        return listOf(
            Channel(
                id = "vx1", callsign = "VX1", displayName = "vx1", badge = "Demo live",
                isDemoLive = true, catchupWindowSeconds = 0, healthState = "healthy",
                nowPlaying = "After the Rain · S1 E1", nextPlaying = "The Harbour · S1 E1",
                schedule = listOf(
                    slot("s_vx1_1", "After the Rain", "S1 E1 · The Arrival", 0, restart = false, isNow = true),
                    slot("s_vx1_2", "The Harbour", "S1 E1 · Low Tide", 1, restart = false, isNow = false)
                )
            ),
            Channel(
                id = "vx2", callsign = "VX2", displayName = "vx2", badge = "Demo live",
                isDemoLive = true, catchupWindowSeconds = 0, healthState = "healthy",
                nowPlaying = "Flatmates · S1 E1", nextPlaying = "Northern Beats · S1 E1",
                schedule = listOf(
                    slot("s_vx2_1", "Flatmates", "S1 E1 · Spare Key", 0, restart = false, isNow = true),
                    slot("s_vx2_2", "Northern Beats", "S1 E1 · Subterranean", 1, restart = false, isNow = false)
                )
            ),
            Channel(
                id = "vx3", callsign = "VX3", displayName = "vx3", badge = "Demo live",
                isDemoLive = true, catchupWindowSeconds = 1800, healthState = "healthy",
                nowPlaying = "A Taste of Home · S1 E1", nextPlaying = "Canal Street Noir · S1 E1",
                schedule = listOf(
                    slot("s_vx3_1", "A Taste of Home", "S1 E1 · Lancashire Hotpot", 0, restart = true, isNow = true),
                    slot("s_vx3_2", "Canal Street Noir", "S1 E1 · Late Broadcast", 1, restart = false, isNow = false)
                )
            ),
            Channel(
                id = "vx4", callsign = "VX4", displayName = "vx4", badge = "Demo live",
                isDemoLive = true, catchupWindowSeconds = 0, healthState = "healthy",
                nowPlaying = "Wild After Dark · S1 E1", nextPlaying = "Pennine Rescue · S1 E1",
                schedule = listOf(
                    slot("s_vx4_1", "Wild After Dark", "S1 E1 · City Shadows", 0, restart = false, isNow = true),
                    slot("s_vx4_2", "Pennine Rescue", "S1 E1 · Whiteout Ridge", 1, restart = false, isNow = false)
                )
            )
        )
    }

    fun initialWatchlistForProfile(profileId: String): List<String> = when (profileId) {
        "p1" -> listOf("after_the_rain", "the_harbour")
        "p2" -> listOf("flatmates")
        else -> emptyList()
    }

    fun initialProgressForProfile(profileId: String): List<PlaybackProgress> = when (profileId) {
        "p1" -> listOf(
            PlaybackProgress(
                profileId = "p1",
                episodeId = "the_harbour_s1e1",
                playbackSessionId = "seed_s1",
                positionSeconds = 12.0,
                durationSeconds = 20.0,
                accumulatedWatchSeconds = 12.0,
                updateSequence = 3,
                observedAtEpochMs = System.currentTimeMillis() - 7_200_000L,
                completionState = "in_progress",
                isSynced = true
            ),
            PlaybackProgress(
                profileId = "p1",
                episodeId = "flatmates_s1e1",
                playbackSessionId = "seed_s2",
                positionSeconds = 7.0,
                durationSeconds = 20.0,
                accumulatedWatchSeconds = 7.0,
                updateSequence = 2,
                observedAtEpochMs = System.currentTimeMillis() - 18_000_000L,
                completionState = "in_progress",
                isSynced = true
            )
        )
        else -> emptyList()
    }

    fun authorizeStandaloneSession(
        profile: UserProfile,
        targetType: String,
        targetId: String,
        isPremium: Boolean
    ): Result<PlaybackSession> {
        if (targetType == "channel") {
            val ch = buildChannels().find { it.id == targetId }
                ?: return Result.failure(IllegalArgumentException("Channel not found"))
            return Result.success(
                PlaybackSession(
                    sessionId = "local_ps_${System.currentTimeMillis()}",
                    targetType = "channel",
                    targetId = ch.id,
                    streamUrl = "asset:///media/${ch.assetKey}/master.m3u8",
                    captionsUrl = "asset:///media/${ch.assetKey}/captions_en.vtt",
                    expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + 180L,
                    actualDurationSeconds = 24.0,
                    provenanceLabel = "Demo live · Authorised continuous synthetic HLS"
                )
            )
        }

        val prog = programmes.find { p -> p.episodes.any { it.id == targetId } }
            ?: return Result.failure(IllegalArgumentException("Programme not found"))
        val ep = prog.episodes.first { it.id == targetId }

        if (profile.isKids && !prog.isKidsEligible) {
            return Result.failure(IllegalStateException("Restricted on Kids profile (${profile.name})"))
        }
        if (!ep.isAvailable || ep.assetKey.isBlank()) {
            return Result.failure(IllegalStateException(ep.unavailableReason ?: "This episode is currently unavailable"))
        }
        if (ep.requiresPremium && !isPremium) {
            return Result.failure(IllegalStateException("Premium subscription required (enable in Profile > Subscription Sandbox)"))
        }

        return Result.success(
            PlaybackSession(
                sessionId = "local_ps_${System.currentTimeMillis()}",
                targetType = "episode",
                targetId = ep.id,
                streamUrl = "asset:///media/${ep.assetKey}/master.m3u8",
                captionsUrl = "asset:///media/${ep.assetKey}/captions_en.vtt",
                expiresAtEpochSec = (System.currentTimeMillis() / 1000L) + 180L,
                actualDurationSeconds = ep.actualDurationSeconds,
                provenanceLabel = ep.provenanceLabel,
                adCueLabel = if (!isPremium) "Test Advert · Manchester Arts Showcase (Demo)" else null,
                adCueDurationSeconds = if (!isPremium) 5 else 0
            )
        )
    }
}

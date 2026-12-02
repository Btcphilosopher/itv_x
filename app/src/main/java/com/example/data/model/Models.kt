package com.example.data.model

import kotlinx.serialization.Serializable

@Serializable
data class BrandConfig(
    val wordmarkPrefix: String = "vista",
    val wordmarkSuffix: String = "X",
    val accentHex: String = "#DFFF24",
    val conceptNotice: String = "Independent design concept · Illustrative programmes"
)

@Serializable
data class UserProfile(
    val id: String,
    val accountId: String = "acc_demo",
    val name: String,
    val isKids: Boolean = false,
    val avatarColor: String = "#DFFF24",
    val preferredGenres: List<String> = listOf("Drama", "Mystery"),
    val personalizationEnabled: Boolean = true,
    val timezoneId: String = "Europe/London"
)

@Serializable
data class RenditionInfo(
    val label: String,
    val width: Int,
    val height: Int,
    val bitrateBps: Int
)

@Serializable
data class CaptionTrackInfo(
    val language: String,
    val label: String,
    val format: String = "text/vtt"
)

@Serializable
data class AudioTrackInfo(
    val language: String,
    val label: String,
    val channels: Int = 2,
    val codec: String = "mp4a.40.2"
)

@Serializable
data class Episode(
    val id: String,
    val seriesId: String,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val synopsis: String,
    val editorialDurationMinutes: Int,
    val actualDurationSeconds: Double,
    val introStartSeconds: Double? = null,
    val introEndSeconds: Double? = null,
    val thumbnailKey: String,
    val assetKey: String,
    val isAvailable: Boolean = true,
    val unavailableReason: String? = null,
    val requiresPremium: Boolean = false,
    val isTestFootage: Boolean = true,
    val provenanceLabel: String = "Authorised synthetic test footage · Multi-rendition HLS",
    val renditions: List<RenditionInfo> = emptyList(),
    val captions: List<CaptionTrackInfo> = emptyList(),
    val audioTracks: List<AudioTrackInfo> = emptyList()
)

@Serializable
data class Season(
    val id: String,
    val seasonNumber: Int,
    val title: String,
    val episodes: List<Episode>
)

@Serializable
data class Programme(
    val id: String,
    val title: String,
    val tagline: String = "",
    val synopsis: String,
    val genre: String,
    val badge: String = "",
    val collections: List<String> = emptyList(),
    val isKidsEligible: Boolean = true,
    val isFeatured: Boolean = false,
    val totalEpisodes: Int,
    val heroImageKey: String,
    val isAvailable: Boolean = true,
    val unavailableReason: String? = null,
    val seasons: List<Season> = emptyList(),
    val episodes: List<Episode> = emptyList()
)

@Serializable
data class ScheduleSlot(
    val id: String,
    val programmeTitle: String,
    val episodeLabel: String,
    val startUtcIso: String,
    val endUtcIso: String,
    val restartEnabled: Boolean = false,
    val isNow: Boolean = false
)

@Serializable
data class Channel(
    val id: String,
    val callsign: String,
    val displayName: String,
    val badge: String = "Demo live",
    val isDemoLive: Boolean = true,
    val catchupWindowSeconds: Int = 0,
    val healthState: String = "healthy",
    val nowPlaying: String,
    val nextPlaying: String,
    val assetKey: String = "demo_live_ch1",
    val schedule: List<ScheduleSlot> = emptyList()
)

@Serializable
data class PlaybackSession(
    val sessionId: String,
    val targetType: String,
    val targetId: String,
    val streamUrl: String,
    val captionsUrl: String? = null,
    val expiresAtEpochSec: Long,
    val actualDurationSeconds: Double,
    val provenanceLabel: String,
    val adCueLabel: String? = null,
    val adCueDurationSeconds: Int = 0
)

@Serializable
data class PlaybackProgress(
    val profileId: String,
    val episodeId: String,
    val playbackSessionId: String,
    val positionSeconds: Double,
    val durationSeconds: Double,
    val accumulatedWatchSeconds: Double = 0.0,
    val updateSequence: Int = 1,
    val observedAtEpochMs: Long = System.currentTimeMillis(),
    val completionState: String = "in_progress",
    val isSynced: Boolean = true
)

@Serializable
data class SubscriptionInfo(
    val accountId: String = "acc_demo",
    val planId: String = "plan_free",
    val planName: String = "Free Ad-Supported",
    val tier: String = "free",
    val adFree: Boolean = false,
    val status: String = "active",
    val isSandbox: Boolean = true
)

@Serializable
data class AuthSession(
    val isSignedIn: Boolean = true,
    val accountId: String = "acc_demo",
    val email: String = "nadia@vistax.demo",
    val territory: String = "GB",
    val accessToken: String? = null
)

// Retrofit DTOs matching /api/v1/* snake_case JSON
data class BrandConfigDto(
    val wordmark_prefix: String,
    val wordmark_suffix: String,
    val accent_hex: String,
    val concept_notice: String
)

data class SignInRequestDto(val email: String, val password: String)
data class RecoverRequestDto(val email: String)
data class RecoverConfirmDto(val email: String, val recovery_code: String, val new_password: String)

data class ProfileDto(
    val id: String,
    val account_id: String,
    val name: String,
    val is_kids: Boolean = false,
    val avatar_color: String = "#DFFF24",
    val preferred_genres: List<String> = emptyList(),
    val personalization_enabled: Boolean = true,
    val timezone_id: String = "Europe/London"
)

data class AuthResponseDto(
    val access_token: String,
    val token_type: String,
    val account_id: String,
    val email: String,
    val territory: String,
    val profiles: List<ProfileDto>
)

data class ProfilePreferencesPatchDto(
    val personalization_enabled: Boolean? = null,
    val timezone_id: String? = null,
    val preferred_genres: List<String>? = null
)

data class RenditionDto(val label: String, val width: Int, val height: Int, val bitrate_bps: Int)
data class CaptionTrackDto(val language: String, val label: String, val format: String)
data class AudioTrackDto(val language: String, val label: String, val channels: Int, val codec: String)

data class EpisodeDto(
    val id: String,
    val series_id: String,
    val season_number: Int,
    val episode_number: Int,
    val title: String,
    val synopsis: String,
    val editorial_duration_minutes: Int,
    val actual_duration_seconds: Double,
    val intro_start_seconds: Double? = null,
    val intro_end_seconds: Double? = null,
    val thumbnail_key: String,
    val is_available: Boolean = true,
    val unavailable_reason: String? = null,
    val requires_premium: Boolean = false,
    val is_test_footage: Boolean = true,
    val provenance_label: String = "",
    val renditions: List<RenditionDto> = emptyList(),
    val captions: List<CaptionTrackDto> = emptyList(),
    val audio_tracks: List<AudioTrackDto> = emptyList()
)

data class SeasonDto(val id: String, val season_number: Int, val title: String, val episodes: List<EpisodeDto>)

data class ProgrammeDto(
    val id: String,
    val title: String,
    val tagline: String,
    val synopsis: String,
    val genre: String,
    val badge: String,
    val collections: List<String>,
    val is_kids_eligible: Boolean,
    val is_featured: Boolean,
    val total_episodes: Int,
    val hero_image_key: String,
    val is_available: Boolean = true,
    val unavailable_reason: String? = null,
    val seasons: List<SeasonDto> = emptyList(),
    val episodes: List<EpisodeDto> = emptyList()
)

data class SearchResponseDto(
    val query: String,
    val genre: String?,
    val programmes: List<ProgrammeDto>,
    val episodes: List<EpisodeDto>
)

data class PlaybackAuthorizeRequestDto(
    val profile_id: String,
    val target_type: String,
    val target_id: String,
    val territory: String? = null
)

data class PlaybackSessionDto(
    val session_id: String,
    val target_type: String,
    val target_id: String,
    val stream_url: String,
    val captions_url: String? = null,
    val expires_at: String,
    val actual_duration_seconds: Double,
    val provenance_label: String,
    val ad_cue_label: String? = null,
    val ad_cue_duration_seconds: Int = 0
)

data class ProgressUpsertDto(
    val profile_id: String,
    val episode_id: String,
    val playback_session_id: String,
    val position_seconds: Double,
    val duration_seconds: Double,
    val watch_delta_seconds: Double,
    val update_sequence: Int,
    val observed_at: String,
    val completion_state: String,
    val is_intentional_restart: Boolean = false
)

data class ProgressOutDto(
    val profile_id: String,
    val episode_id: String,
    val playback_session_id: String,
    val position_seconds: Double,
    val duration_seconds: Double,
    val accumulated_watch_seconds: Double,
    val update_sequence: Int,
    val observed_at: String,
    val completion_state: String,
    val updated_at: String,
    val accepted: Boolean = true,
    val conflict_resolution: String = "applied"
)

data class WatchlistToggleDto(val profile_id: String, val programme_id: String)

data class ScheduleSlotDto(
    val id: String,
    val programme_title: String,
    val episode_label: String,
    val start_utc: String,
    val end_utc: String,
    val restart_enabled: Boolean,
    val is_now: Boolean
)

data class ChannelDto(
    val id: String,
    val callsign: String,
    val display_name: String,
    val badge: String,
    val is_demo_live: Boolean,
    val catchup_window_seconds: Int,
    val health_state: String,
    val now_playing: String,
    val next_playing: String,
    val schedule: List<ScheduleSlotDto> = emptyList()
)

data class SubscriptionDto(
    val account_id: String,
    val plan_id: String,
    val plan_name: String,
    val tier: String,
    val ad_free: Boolean,
    val status: String,
    val is_sandbox: Boolean
)

data class SubscriptionSimulateDto(
    val account_id: String,
    val plan_id: String,
    val provider_event_id: String
)

package com.example.data.repository

import android.content.Context
import com.example.BuildConfig
import com.example.data.api.VistaXApiService
import com.example.data.local.CachedChannelEntity
import com.example.data.local.CachedProgrammeEntity
import com.example.data.local.CachedWatchlistEntity
import com.example.data.local.KeystoreTokenStore
import com.example.data.local.LocalDemoCatalog
import com.example.data.local.PendingProgressEntity
import com.example.data.local.PreferencesStore
import com.example.data.local.SecureTokenStore
import com.example.data.local.StoredProgressEntity
import com.example.data.local.VistaXDatabase
import com.example.data.model.AudioTrackInfo
import com.example.data.model.AuthSession
import com.example.data.model.BrandConfig
import com.example.data.model.CaptionTrackInfo
import com.example.data.model.Channel
import com.example.data.model.Episode
import com.example.data.model.PlaybackAuthorizeRequestDto
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlaybackSession
import com.example.data.model.ProfileDto
import com.example.data.model.ProfilePreferencesPatchDto
import com.example.data.model.Programme
import com.example.data.model.ProgrammeDto
import com.example.data.model.ProgressOutDto
import com.example.data.model.ProgressUpsertDto
import com.example.data.model.RecoverConfirmDto
import com.example.data.model.RecoverRequestDto
import com.example.data.model.RenditionInfo
import com.example.data.model.ScheduleSlot
import com.example.data.model.Season
import com.example.data.model.SignInRequestDto
import com.example.data.model.SubscriptionInfo
import com.example.data.model.SubscriptionSimulateDto
import com.example.data.model.UserProfile
import com.example.data.model.WatchlistToggleDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.time.Instant
import java.util.concurrent.TimeUnit

class VistaXRepository(
    context: Context,
    val preferencesStore: PreferencesStore = PreferencesStore(context),
    val tokenStore: SecureTokenStore = KeystoreTokenStore(context),
    private val db: VistaXDatabase = VistaXDatabase.build(context)
) {
    private val dao = db.cacheDao()
    private val json = Json { ignoreUnknownKeys = true }

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val token = runBlocking { tokenStore.readToken() }
            val req = if (!token.isNullOrBlank()) {
                chain.request().newBuilder().header("Authorization", "Bearer $token").build()
            } else {
                chain.request()
            }
            chain.proceed(req)
        }
        .addInterceptor(HttpLoggingInterceptor().apply { level = HttpLoggingInterceptor.Level.BASIC })
        .build()

    private val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()

    private val api: VistaXApiService = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(VistaXApiService::class.java)

    @Volatile
    var isBackendOnline: Boolean = false
        private set

    private var localProfiles = LocalDemoCatalog.profiles.toMutableList()
    private var localSubscription = SubscriptionInfo()
    private var localAuthSession = AuthSession()

    init {
        // Seed initial isolated progress/watchlists into Room if empty for immediate first-launch polish
        runBlocking {
            seedRoomDefaultsIfNeeded()
        }
    }

    private suspend fun seedRoomDefaultsIfNeeded() {
        if (dao.getProgressList("p1").isEmpty()) {
            LocalDemoCatalog.initialProgressForProfile("p1").forEach { prog ->
                dao.upsertProgress(
                    StoredProgressEntity(
                        profileId = prog.profileId,
                        episodeId = prog.episodeId,
                        playbackSessionId = prog.playbackSessionId,
                        positionSeconds = prog.positionSeconds,
                        durationSeconds = prog.durationSeconds,
                        accumulatedWatchSeconds = prog.accumulatedWatchSeconds,
                        updateSequence = prog.updateSequence,
                        observedAtEpochMs = prog.observedAtEpochMs,
                        completionState = prog.completionState,
                        isSynced = true
                    )
                )
            }
        }
        if (dao.getWatchlistRaw("p1").isEmpty()) {
            LocalDemoCatalog.initialWatchlistForProfile("p1").forEach { pid ->
                dao.upsertWatchlistItem(CachedWatchlistEntity("p1", pid, System.currentTimeMillis()))
            }
        }
        if (dao.getWatchlistRaw("p2").isEmpty()) {
            LocalDemoCatalog.initialWatchlistForProfile("p2").forEach { pid ->
                dao.upsertWatchlistItem(CachedWatchlistEntity("p2", pid, System.currentTimeMillis()))
            }
        }
    }

    private suspend fun isOfflineForced(): Boolean = preferencesStore.preferences.first().simulateOffline

    suspend fun fetchBrandConfig(): BrandConfig {
        val prefs = preferencesStore.preferences.first()
        if (!isOfflineForced()) {
            runCatching { api.getBrandConfig() }.getOrNull()?.let { dto ->
                isBackendOnline = true
                return BrandConfig(
                    wordmarkPrefix = prefs.wordmarkPrefix.ifBlank { dto.wordmark_prefix },
                    wordmarkSuffix = dto.wordmark_suffix,
                    accentHex = dto.accent_hex,
                    conceptNotice = dto.concept_notice
                )
            }
        }
        isBackendOnline = false
        return BrandConfig(wordmarkPrefix = prefs.wordmarkPrefix)
    }

    suspend fun signIn(email: String, password: String): Result<AuthSession> {
        if (isOfflineForced()) {
            return Result.failure(IllegalStateException("Offline mode active"))
        }
        val remote = runCatching { api.signIn(SignInRequestDto(email.trim(), password)) }
        remote.onSuccess { res ->
            tokenStore.saveToken(res.access_token)
            localProfiles = res.profiles.map { it.toDomain() }.toMutableList()
            localAuthSession = AuthSession(true, res.account_id, res.email, res.territory, res.access_token)
            isBackendOnline = true
            return Result.success(localAuthSession)
        }
        // Standalone demo credential check when remote FastAPI is not running
        if (email.trim().equals("nadia@vistax.demo", ignoreCase = true) && password == "vistax-demo-pass") {
            tokenStore.saveToken("demo_local_signed_token")
            localAuthSession = AuthSession(true, "acc_demo", "nadia@vistax.demo", "GB", "demo_local_signed_token")
            return Result.success(localAuthSession)
        }
        return Result.failure(IllegalArgumentException("Invalid credentials or server unavailable"))
    }

    suspend fun signOut() {
        tokenStore.clearToken()
        localAuthSession = AuthSession(isSignedIn = false, accountId = "", email = "", territory = "GB")
    }

    suspend fun requestRecovery(email: String): String {
        if (!isOfflineForced()) {
            runCatching { api.requestRecovery(RecoverRequestDto(email)) }.getOrNull()?.let {
                return it["message"] ?: "Recovery code issued"
            }
        }
        return "Demo recovery code issued (sandbox code: 123456)."
    }

    suspend fun confirmRecovery(email: String, code: String, newPassword: String): Result<Unit> {
        if (!isOfflineForced()) {
            val res = runCatching { api.confirmRecovery(RecoverConfirmDto(email, code, newPassword)) }
            if (res.isSuccess) return Result.success(Unit)
        }
        return if (code == "123456" && newPassword.length >= 6) Result.success(Unit)
        else Result.failure(IllegalArgumentException("Invalid recovery code or password too short"))
    }

    suspend fun getProfiles(): List<UserProfile> {
        if (!isOfflineForced()) {
            runCatching { api.getProfiles() }.getOrNull()?.let { list ->
                isBackendOnline = true
                localProfiles = list.map { it.toDomain() }.toMutableList()
                return localProfiles
            }
        }
        isBackendOnline = false
        return localProfiles
    }

    suspend fun updateProfilePreferences(
        profileId: String,
        personalizationEnabled: Boolean? = null,
        timezoneId: String? = null
    ): UserProfile? {
        if (!isOfflineForced()) {
            runCatching {
                api.updateProfilePreferences(
                    profileId,
                    ProfilePreferencesPatchDto(
                        personalization_enabled = personalizationEnabled,
                        timezone_id = timezoneId
                    )
                )
            }.getOrNull()?.let { dto ->
                val updated = dto.toDomain()
                localProfiles = localProfiles.map { if (it.id == profileId) updated else it }.toMutableList()
                return updated
            }
        }
        localProfiles = localProfiles.map { p ->
            if (p.id == profileId) p.copy(
                personalizationEnabled = personalizationEnabled ?: p.personalizationEnabled,
                timezoneId = timezoneId ?: p.timezoneId
            ) else p
        }.toMutableList()
        return localProfiles.find { it.id == profileId }
    }

    suspend fun getProgrammes(profile: UserProfile?): List<Programme> {
        if (!isOfflineForced()) {
            val remote = runCatching { api.getProgrammes(profileId = profile?.id) }.getOrNull()
            if (remote != null) {
                isBackendOnline = true
                val mapped = remote.map { it.toDomain() }
                val now = System.currentTimeMillis()
                dao.upsertProgrammes(mapped.map { CachedProgrammeEntity(it.id, json.encodeToString(it), now) })
                dao.pruneProgrammes(50)
                return mapped
            }
        }
        isBackendOnline = false
        val cached = dao.getProgrammes()
        val list = if (cached.isNotEmpty()) {
            cached.mapNotNull { runCatching { json.decodeFromString<Programme>(it.jsonPayload) }.getOrNull() }
        } else {
            LocalDemoCatalog.programmes
        }
        return if (profile?.isKids == true) list.filter { it.isKidsEligible } else list
    }

    suspend fun getRecommendations(profile: UserProfile): List<Programme> {
        if (!isOfflineForced()) {
            runCatching { api.getRecommendations(profile.id) }.getOrNull()?.let { list ->
                isBackendOnline = true
                return list.map { it.toDomain() }
            }
        }
        val base = getProgrammes(profile)
        if (!profile.personalizationEnabled) return base
        val interests = profile.preferredGenres.map { it.lowercase() }.toSet()
        return base.sortedByDescending { p ->
            var score = 0
            if (p.genre.lowercase() in interests) score += 20
            if ("Recently Added" in p.collections) score += 8
            if (p.isFeatured) score += 5
            score
        }
    }

    suspend fun search(query: String, genre: String?, profile: UserProfile?): Pair<List<Programme>, List<Episode>> {
        if (!isOfflineForced()) {
            runCatching {
                api.search(query = query, genre = genre, profileId = profile?.id)
            }.getOrNull()?.let { resp ->
                isBackendOnline = true
                return resp.programmes.map { it.toDomain() } to resp.episodes.map { it.toDomain() }
            }
        }
        val all = getProgrammes(profile)
        val needle = query.trim().lowercase()
        val filteredProgs = all.filter { p ->
            (genre == null || genre == "All" || p.genre.equals(genre, ignoreCase = true)) &&
                (needle.isBlank() || p.title.lowercase().contains(needle) || p.genre.lowercase().contains(needle) || p.synopsis.lowercase().contains(needle))
        }
        val epHits = if (needle.isBlank()) emptyList() else all.flatMap { it.episodes }.filter {
            (genre == null || genre == "All" || all.find { p -> p.id == it.seriesId }?.genre.equals(genre, true)) &&
                (it.title.lowercase().contains(needle) || it.synopsis.lowercase().contains(needle))
        }
        return filteredProgs to epHits
    }

    suspend fun getWatchlistIds(profileId: String): Set<String> {
        if (!isOfflineForced()) {
            runCatching { api.getWatchlist(profileId) }.getOrNull()?.let { remote ->
                isBackendOnline = true
                dao.clearSyncedWatchlistForProfile(profileId)
                val now = System.currentTimeMillis()
                remote.forEach { dto ->
                    dao.upsertWatchlistItem(CachedWatchlistEntity(profileId, dto.id, now, null))
                }
            }
        }
        return dao.getWatchlistRaw(profileId)
            .filter { it.pendingAction != "remove" }
            .map { it.programmeId }
            .toSet()
    }

    /**
     * Optimistic watchlist toggle with rollback support when server rejects.
     */
    suspend fun toggleWatchlist(profileId: String, programmeId: String, currentlySaved: Boolean): Result<Boolean> {
        val now = System.currentTimeMillis()
        // Optimistically persist in Room
        if (currentlySaved) {
            dao.upsertWatchlistItem(CachedWatchlistEntity(profileId, programmeId, now, "remove"))
        } else {
            dao.upsertWatchlistItem(CachedWatchlistEntity(profileId, programmeId, now, "add"))
        }

        if (!isOfflineForced()) {
            val res = runCatching {
                if (currentlySaved) {
                    api.removeFromWatchlist(profileId, programmeId)
                } else {
                    api.addToWatchlist(WatchlistToggleDto(profileId, programmeId))
                }
            }
            if (res.isSuccess) {
                isBackendOnline = true
                if (currentlySaved) dao.deleteWatchlistItem(profileId, programmeId)
                else dao.upsertWatchlistItem(CachedWatchlistEntity(profileId, programmeId, now, null))
                return Result.success(!currentlySaved)
            } else {
                // Rollback optimistic change on HTTP rejection (4xx) vs keep queued if offline
                val msg = res.exceptionOrNull()?.message.orEmpty()
                if ("400" in msg || "403" in msg || "404" in msg) {
                    if (currentlySaved) dao.upsertWatchlistItem(CachedWatchlistEntity(profileId, programmeId, now, null))
                    else dao.deleteWatchlistItem(profileId, programmeId)
                    return Result.failure(res.exceptionOrNull() ?: IllegalStateException("Watchlist rejected"))
                }
            }
        }
        return Result.success(!currentlySaved)
    }

    suspend fun getProgressList(profileId: String): List<PlaybackProgress> {
        if (!isOfflineForced()) {
            flushPendingProgress()
            runCatching { api.getProgress(profileId) }.getOrNull()?.let { list ->
                isBackendOnline = true
                list.forEach { dto ->
                    dao.upsertProgress(
                        StoredProgressEntity(
                            profileId = dto.profile_id,
                            episodeId = dto.episode_id,
                            playbackSessionId = dto.playback_session_id,
                            positionSeconds = dto.position_seconds,
                            durationSeconds = dto.duration_seconds,
                            accumulatedWatchSeconds = dto.accumulated_watch_seconds,
                            updateSequence = dto.update_sequence,
                            observedAtEpochMs = parseEpochMs(dto.observed_at),
                            completionState = dto.completion_state,
                            isSynced = true
                        )
                    )
                }
            }
        }
        return dao.getProgressList(profileId).map { it.toDomain() }
    }

    suspend fun getPendingProgressCount(): Int = dao.getPendingQueue().size

    /**
     * Save progress using documented conflict policy:
     * - Never blindly take max(position); intentional restarts reset position cleanly.
     * - Reject stale sequence numbers for the same session.
     * - Queue to Room pending queue when offline and flush automatically upon reconnect.
     */
    suspend fun saveProgress(
        profileId: String,
        episodeId: String,
        sessionId: String,
        positionSeconds: Double,
        durationSeconds: Double,
        watchDeltaSeconds: Double,
        updateSequence: Int,
        isIntentionalRestart: Boolean = false
    ): PlaybackProgress {
        val nowMs = System.currentTimeMillis()
        val clampedPos = positionSeconds.coerceIn(0.0, durationSeconds.coerceAtLeast(1.0))
        val completionState = when {
            isIntentionalRestart -> "restarted"
            durationSeconds > 0 && clampedPos >= durationSeconds * 0.92 -> "completed"
            else -> "in_progress"
        }

        val existing = dao.getEpisodeProgress(profileId, episodeId)
        val shouldApplyLocally = existing == null ||
            isIntentionalRestart ||
            existing.playbackSessionId != sessionId ||
            updateSequence > existing.updateSequence

        if (shouldApplyLocally) {
            val accWatch = (existing?.accumulatedWatchSeconds ?: 0.0) + watchDeltaSeconds
            dao.upsertProgress(
                StoredProgressEntity(
                    profileId = profileId,
                    episodeId = episodeId,
                    playbackSessionId = sessionId,
                    positionSeconds = clampedPos,
                    durationSeconds = durationSeconds,
                    accumulatedWatchSeconds = accWatch,
                    updateSequence = updateSequence,
                    observedAtEpochMs = nowMs,
                    completionState = if (completionState == "restarted") "in_progress" else completionState,
                    isSynced = false
                )
            )
        }

        val pendingItem = PendingProgressEntity(
            profileId = profileId,
            episodeId = episodeId,
            playbackSessionId = sessionId,
            positionSeconds = clampedPos,
            durationSeconds = durationSeconds,
            watchDeltaSeconds = watchDeltaSeconds,
            updateSequence = updateSequence,
            observedAtEpochMs = nowMs,
            completionState = completionState,
            isIntentionalRestart = isIntentionalRestart
        )

        if (!isOfflineForced()) {
            val remote = runCatching {
                api.upsertProgress(
                    ProgressUpsertDto(
                        profile_id = profileId,
                        episode_id = episodeId,
                        playback_session_id = sessionId,
                        position_seconds = clampedPos,
                        duration_seconds = durationSeconds,
                        watch_delta_seconds = watchDeltaSeconds,
                        update_sequence = updateSequence,
                        observed_at = Instant.ofEpochMilli(nowMs).toString(),
                        completion_state = completionState,
                        is_intentional_restart = isIntentionalRestart
                    )
                )
            }.getOrNull()
            if (remote != null) {
                isBackendOnline = true
                dao.upsertProgress(remote.toEntity())
                return remote.toDomain()
            }
        }

        dao.enqueueProgress(pendingItem)
        dao.prunePendingQueue(100)
        return (dao.getEpisodeProgress(profileId, episodeId))!!.toDomain()
    }

    suspend fun flushPendingProgress(): Int {
        if (isOfflineForced()) return 0
        val queue = dao.getPendingQueue()
        var flushed = 0
        for (item in queue) {
            val res = runCatching {
                api.upsertProgress(
                    ProgressUpsertDto(
                        profile_id = item.profileId,
                        episode_id = item.episodeId,
                        playback_session_id = item.playbackSessionId,
                        position_seconds = item.positionSeconds,
                        duration_seconds = item.durationSeconds,
                        watch_delta_seconds = item.watchDeltaSeconds,
                        update_sequence = item.updateSequence,
                        observed_at = Instant.ofEpochMilli(item.observedAtEpochMs).toString(),
                        completion_state = item.completionState,
                        is_intentional_restart = item.isIntentionalRestart
                    )
                )
            }.getOrNull() ?: break
            dao.upsertProgress(res.toEntity())
            dao.deletePendingItem(item.queueId)
            flushed++
        }
        return flushed
    }

    suspend fun clearProfileHistory(profileId: String) {
        dao.clearProgressForProfile(profileId)
        if (!isOfflineForced()) {
            runCatching { api.clearHistory(profileId) }
        }
    }

    suspend fun authorizePlayback(
        profile: UserProfile,
        targetType: String,
        targetId: String
    ): Result<PlaybackSession> {
        if (!isOfflineForced()) {
            val remote = runCatching {
                api.authorizePlayback(
                    PlaybackAuthorizeRequestDto(
                        profile_id = profile.id,
                        target_type = targetType,
                        target_id = targetId,
                        territory = localAuthSession.territory
                    )
                )
            }
            remote.onSuccess { dto ->
                isBackendOnline = true
                return Result.success(
                    PlaybackSession(
                        sessionId = dto.session_id,
                        targetType = dto.target_type,
                        targetId = dto.target_id,
                        streamUrl = dto.stream_url,
                        captionsUrl = dto.captions_url,
                        expiresAtEpochSec = parseEpochMs(dto.expires_at) / 1000L,
                        actualDurationSeconds = dto.actual_duration_seconds,
                        provenanceLabel = dto.provenance_label,
                        adCueLabel = dto.ad_cue_label,
                        adCueDurationSeconds = dto.ad_cue_duration_seconds
                    )
                )
            }
            val err = remote.exceptionOrNull()
            if (err is retrofit2.HttpException) {
                val msg = when (err.code()) {
                    402 -> "Premium subscription required (enable in Profile > Subscription Sandbox)"
                    403 -> "Unavailable for this profile, territory, or availability window"
                    409 -> "Media pipeline verification pending"
                    else -> "Playback authorisation failed (${err.code()})"
                }
                return Result.failure(IllegalStateException(msg))
            }
        }
        isBackendOnline = false
        return LocalDemoCatalog.authorizeStandaloneSession(
            profile = profile,
            targetType = targetType,
            targetId = targetId,
            isPremium = localSubscription.tier == "premium"
        )
    }

    suspend fun getChannels(): List<Channel> {
        if (!isOfflineForced()) {
            runCatching { api.getChannels() }.getOrNull()?.let { list ->
                isBackendOnline = true
                val mapped = list.map { dto ->
                    Channel(
                        id = dto.id,
                        callsign = dto.callsign,
                        displayName = dto.display_name,
                        badge = dto.badge,
                        isDemoLive = dto.is_demo_live,
                        catchupWindowSeconds = dto.catchup_window_seconds,
                        healthState = dto.health_state,
                        nowPlaying = dto.now_playing,
                        nextPlaying = dto.next_playing,
                        schedule = dto.schedule.map { sl ->
                            ScheduleSlot(
                                id = sl.id,
                                programmeTitle = sl.programme_title,
                                episodeLabel = sl.episode_label,
                                startUtcIso = sl.start_utc,
                                endUtcIso = sl.end_utc,
                                restartEnabled = sl.restart_enabled,
                                isNow = sl.is_now
                            )
                        }
                    )
                }
                val now = System.currentTimeMillis()
                dao.upsertChannels(mapped.map { CachedChannelEntity(it.id, json.encodeToString(it), now) })
                return mapped
            }
        }
        isBackendOnline = false
        val cached = dao.getChannels()
        if (cached.isNotEmpty()) {
            return cached.mapNotNull { runCatching { json.decodeFromString<Channel>(it.jsonPayload) }.getOrNull() }
        }
        return LocalDemoCatalog.buildChannels()
    }

    suspend fun getSubscription(): SubscriptionInfo {
        if (!isOfflineForced() && localAuthSession.accountId.isNotBlank()) {
            runCatching { api.getSubscription(localAuthSession.accountId) }.getOrNull()?.let { dto ->
                localSubscription = SubscriptionInfo(
                    accountId = dto.account_id,
                    planId = dto.plan_id,
                    planName = dto.plan_name,
                    tier = dto.tier,
                    adFree = dto.ad_free,
                    status = dto.status,
                    isSandbox = dto.is_sandbox
                )
                return localSubscription
            }
        }
        return localSubscription
    }

    suspend fun simulateSubscriptionTier(planId: String): SubscriptionInfo {
        val accId = localAuthSession.accountId.ifBlank { "acc_demo" }
        val eventId = "sandbox_${planId}_${System.currentTimeMillis() / 1000L}"
        if (!isOfflineForced()) {
            runCatching {
                api.simulateSubscriptionEvent(SubscriptionSimulateDto(accId, planId, eventId))
            }.getOrNull()?.let { dto ->
                localSubscription = SubscriptionInfo(
                    accountId = dto.account_id,
                    planId = dto.plan_id,
                    planName = dto.plan_name,
                    tier = dto.tier,
                    adFree = dto.ad_free,
                    status = dto.status,
                    isSandbox = dto.is_sandbox
                )
                return localSubscription
            }
        }
        localSubscription = if (planId == "plan_premium") {
            SubscriptionInfo(accId, "plan_premium", "VistaX Premium Sandbox", "premium", adFree = true, status = "active", isSandbox = true)
        } else {
            SubscriptionInfo(accId, "plan_free", "Free Ad-Supported", "free", adFree = false, status = "active", isSandbox = true)
        }
        return localSubscription
    }

    private fun parseEpochMs(iso: String): Long =
        runCatching { Instant.parse(iso).toEpochMilli() }.getOrElse { System.currentTimeMillis() }

    private fun ProfileDto.toDomain() = UserProfile(
        id = id,
        accountId = account_id,
        name = name,
        isKids = is_kids,
        avatarColor = avatar_color,
        preferredGenres = preferred_genres,
        personalizationEnabled = personalization_enabled,
        timezoneId = timezone_id
    )

    private fun ProgrammeDto.toDomain() = Programme(
        id = id,
        title = title,
        tagline = tagline,
        synopsis = synopsis,
        genre = genre,
        badge = badge,
        collections = collections,
        isKidsEligible = is_kids_eligible,
        isFeatured = is_featured,
        totalEpisodes = total_episodes,
        heroImageKey = hero_image_key,
        isAvailable = is_available,
        unavailableReason = unavailable_reason,
        seasons = seasons.map { s -> Season(s.id, s.season_number, s.title, s.episodes.map { it.toDomain() }) },
        episodes = episodes.map { it.toDomain() }
    )

    private fun com.example.data.model.EpisodeDto.toDomain() = Episode(
        id = id,
        seriesId = series_id,
        seasonNumber = season_number,
        episodeNumber = episode_number,
        title = title,
        synopsis = synopsis,
        editorialDurationMinutes = editorial_duration_minutes,
        actualDurationSeconds = actual_duration_seconds,
        introStartSeconds = intro_start_seconds,
        introEndSeconds = intro_end_seconds,
        thumbnailKey = thumbnail_key,
        assetKey = LocalDemoCatalog.programmes
            .flatMap { it.episodes }
            .find { it.id == id }
            ?.assetKey ?: "after_the_rain_s1e1",
        isAvailable = is_available,
        unavailableReason = unavailable_reason,
        requiresPremium = requires_premium,
        isTestFootage = is_test_footage,
        provenanceLabel = provenance_label,
        renditions = renditions.map { RenditionInfo(it.label, it.width, it.height, it.bitrate_bps) },
        captions = captions.map { CaptionTrackInfo(it.language, it.label, it.format) },
        audioTracks = audio_tracks.map { AudioTrackInfo(it.language, it.label, it.channels, it.codec) }
    )

    private fun StoredProgressEntity.toDomain() = PlaybackProgress(
        profileId = profileId,
        episodeId = episodeId,
        playbackSessionId = playbackSessionId,
        positionSeconds = positionSeconds,
        durationSeconds = durationSeconds,
        accumulatedWatchSeconds = accumulatedWatchSeconds,
        updateSequence = updateSequence,
        observedAtEpochMs = observedAtEpochMs,
        completionState = completionState,
        isSynced = isSynced
    )

    private fun ProgressOutDto.toDomain() = PlaybackProgress(
        profileId = profile_id,
        episodeId = episode_id,
        playbackSessionId = playback_session_id,
        positionSeconds = position_seconds,
        durationSeconds = duration_seconds,
        accumulatedWatchSeconds = accumulated_watch_seconds,
        updateSequence = update_sequence,
        observedAtEpochMs = parseEpochMs(observed_at),
        completionState = completion_state,
        isSynced = true
    )

    private fun ProgressOutDto.toEntity() = StoredProgressEntity(
        profileId = profile_id,
        episodeId = episode_id,
        playbackSessionId = playback_session_id,
        positionSeconds = position_seconds,
        durationSeconds = duration_seconds,
        accumulatedWatchSeconds = accumulated_watch_seconds,
        updateSequence = update_sequence,
        observedAtEpochMs = parseEpochMs(observed_at),
        completionState = completion_state,
        isSynced = true
    )
}

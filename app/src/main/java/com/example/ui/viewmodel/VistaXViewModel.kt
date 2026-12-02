package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.LocalDemoCatalog
import com.example.data.model.AuthSession
import com.example.data.model.BrandConfig
import com.example.data.model.Channel
import com.example.data.model.Episode
import com.example.data.model.PlaybackProgress
import com.example.data.model.PlaybackSession
import com.example.data.model.Programme
import com.example.data.model.SubscriptionInfo
import com.example.data.model.UserProfile
import com.example.data.repository.VistaXRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VistaXUiState(
    val brandConfig: BrandConfig = BrandConfig(),
    val authSession: AuthSession = AuthSession(),
    val profiles: List<UserProfile> = LocalDemoCatalog.profiles,
    val currentProfile: UserProfile = LocalDemoCatalog.profiles.first(),
    val programmes: List<Programme> = emptyList(),
    val recommendations: List<Programme> = emptyList(),
    val watchlistIds: Set<String> = emptySet(),
    val progressList: List<PlaybackProgress> = emptyList(),
    val channels: List<Channel> = emptyList(),
    val subscription: SubscriptionInfo = SubscriptionInfo(),
    val preferences: AppPreferences = AppPreferences(),
    val isLoading: Boolean = true,
    val isBackendOnline: Boolean = false,
    val pendingQueueCount: Int = 0,
    val searchQuery: String = "",
    val selectedGenre: String = "All",
    val searchProgrammes: List<Programme> = emptyList(),
    val searchEpisodes: List<Episode> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val activeSession: PlaybackSession? = null,
    val activeEpisode: Episode? = null,
    val activeChannel: Channel? = null,
    val playbackAuthError: String? = null,
    val statusBanner: String? = null,
    val showProfileSheet: Boolean = false
) {
    val watchlistProgrammes: List<Programme>
        get() = programmes.filter { it.id in watchlistIds }

    val featuredProgrammes: List<Programme>
        get() = programmes.filter { it.isFeatured }.ifEmpty { programmes.take(3) }
}

@OptIn(FlowPreview::class)
class VistaXViewModel(private val repository: VistaXRepository) : ViewModel() {
    private val _uiState = MutableStateFlow(VistaXUiState())
    val uiState: StateFlow<VistaXUiState> = _uiState.asStateFlow()

    private val searchCriteria = MutableStateFlow("" to "All")
    private var currentSeq = 0

    init {
        observePreferences()
        observeDebouncedSearch()
        loadInitialData()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            repository.preferencesStore.preferences.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        preferences = prefs,
                        brandConfig = state.brandConfig.copy(wordmarkPrefix = prefs.wordmarkPrefix)
                    )
                }
            }
        }
    }

    private fun observeDebouncedSearch() {
        viewModelScope.launch {
            searchCriteria
                .debounce(280)
                .distinctUntilChanged()
                .collectLatest { (q, genre) ->
                    if (q.isBlank() && genre == "All") {
                        _uiState.update {
                            it.copy(
                                searchProgrammes = it.programmes,
                                searchEpisodes = emptyList(),
                                isSearching = false,
                                searchError = null
                            )
                        }
                        return@collectLatest
                    }
                    _uiState.update { it.copy(isSearching = true, searchError = null) }
                    runCatching {
                        repository.search(q, if (genre == "All") null else genre, _uiState.value.currentProfile)
                    }.onSuccess { (progs, eps) ->
                        _uiState.update {
                            it.copy(
                                searchProgrammes = progs,
                                searchEpisodes = eps,
                                isSearching = false,
                                isBackendOnline = repository.isBackendOnline
                            )
                        }
                    }.onFailure { err ->
                        _uiState.update {
                            it.copy(isSearching = false, searchError = err.message ?: "Search failed")
                        }
                    }
                }
        }
    }

    fun loadInitialData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val brand = repository.fetchBrandConfig()
            val profiles = repository.getProfiles()
            val savedId = _uiState.value.preferences.selectedProfileId
            val current = profiles.find { it.id == savedId } ?: profiles.first()
            val progs = repository.getProgrammes(current)
            val recs = repository.getRecommendations(current)
            val channels = repository.getChannels()
            val wlIds = repository.getWatchlistIds(current.id)
            val progress = repository.getProgressList(current.id)
            val sub = repository.getSubscription()
            val pending = repository.getPendingProgressCount()

            _uiState.update {
                it.copy(
                    brandConfig = brand,
                    profiles = profiles,
                    currentProfile = current,
                    programmes = progs,
                    recommendations = recs,
                    searchProgrammes = progs,
                    channels = channels,
                    watchlistIds = wlIds,
                    progressList = progress,
                    subscription = sub,
                    isLoading = false,
                    isBackendOnline = repository.isBackendOnline,
                    pendingQueueCount = pending
                )
            }
        }
    }

    fun selectProfile(profile: UserProfile) {
        viewModelScope.launch {
            repository.preferencesStore.setSelectedProfileId(profile.id)
            val progs = repository.getProgrammes(profile)
            val recs = repository.getRecommendations(profile)
            val wlIds = repository.getWatchlistIds(profile.id)
            val progress = repository.getProgressList(profile.id)
            _uiState.update {
                it.copy(
                    currentProfile = profile,
                    programmes = progs,
                    recommendations = recs,
                    searchProgrammes = progs,
                    watchlistIds = wlIds,
                    progressList = progress,
                    showProfileSheet = false,
                    statusBanner = "Switched to ${profile.name}"
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchCriteria.value = query to _uiState.value.selectedGenre
    }

    fun selectSearchGenre(genre: String) {
        _uiState.update { it.copy(selectedGenre = genre) }
        searchCriteria.value = _uiState.value.searchQuery to genre
    }

    fun toggleWatchlist(programmeId: String) {
        val profile = _uiState.value.currentProfile
        val currentlySaved = programmeId in _uiState.value.watchlistIds
        // Optimistic UI update
        _uiState.update { state ->
            val next = if (currentlySaved) state.watchlistIds - programmeId else state.watchlistIds + programmeId
            state.copy(watchlistIds = next)
        }
        viewModelScope.launch {
            repository.toggleWatchlist(profile.id, programmeId, currentlySaved)
                .onFailure { err ->
                    // Rollback optimistic change on rejection
                    _uiState.update { state ->
                        val restored = if (currentlySaved) state.watchlistIds + programmeId else state.watchlistIds - programmeId
                        state.copy(
                            watchlistIds = restored,
                            statusBanner = "Watchlist update rolled back: ${err.message}"
                        )
                    }
                }
        }
    }

    fun prepareEpisodePlayback(episodeId: String, restartFromZero: Boolean = false, onReady: (PlaybackSession, Long) -> Unit = { _, _ -> }) {
        val profile = _uiState.value.currentProfile
        val ep = _uiState.value.programmes.flatMap { it.episodes }.find { it.id == episodeId }
        _uiState.update { it.copy(activeEpisode = ep, activeChannel = null, playbackAuthError = null) }

        viewModelScope.launch {
            repository.authorizePlayback(profile, "episode", episodeId)
                .onSuccess { session ->
                    currentSeq = 0
                    val savedPosSec = if (restartFromZero) 0.0 else {
                        _uiState.value.progressList.find { it.episodeId == episodeId }?.positionSeconds ?: 0.0
                    }
                    val resumeMs = (savedPosSec * 1000.0).toLong()
                    _uiState.update { it.copy(activeSession = session, playbackAuthError = null) }
                    onReady(session, resumeMs)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            activeSession = null,
                            playbackAuthError = err.message ?: "Playback not authorised"
                        )
                    }
                }
        }
    }

    fun prepareChannelPlayback(channelId: String, onReady: (PlaybackSession) -> Unit = {}) {
        val profile = _uiState.value.currentProfile
        val channel = _uiState.value.channels.find { it.id == channelId }
        _uiState.update { it.copy(activeChannel = channel, activeEpisode = null, playbackAuthError = null) }

        viewModelScope.launch {
            repository.authorizePlayback(profile, "channel", channelId)
                .onSuccess { session ->
                    _uiState.update { it.copy(activeSession = session, playbackAuthError = null) }
                    onReady(session)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            activeSession = null,
                            playbackAuthError = err.message ?: "Live channel unavailable"
                        )
                    }
                }
        }
    }

    fun renewActiveSession(currentPositionMs: Long, onRenewed: (PlaybackSession, Long) -> Unit) {
        val target = _uiState.value.activeSession?.let { it.targetType to it.targetId }
            ?: _uiState.value.activeEpisode?.let { "episode" to it.id }
            ?: _uiState.value.activeChannel?.let { "channel" to it.id }
            ?: return
        val profile = _uiState.value.currentProfile
        viewModelScope.launch {
            repository.authorizePlayback(profile, target.first, target.second)
                .onSuccess { renewed ->
                    _uiState.update {
                        it.copy(
                            activeSession = renewed,
                            playbackAuthError = null,
                            statusBanner = "Access renewed without losing progress"
                        )
                    }
                    onRenewed(renewed, currentPositionMs)
                }
                .onFailure { err ->
                    _uiState.update { it.copy(playbackAuthError = err.message) }
                }
        }
    }

    fun recordPlaybackProgress(
        episodeId: String,
        positionSeconds: Double,
        durationSeconds: Double,
        watchDeltaSeconds: Double,
        isIntentionalRestart: Boolean = false
    ) {
        val profile = _uiState.value.currentProfile
        val sessionId = _uiState.value.activeSession?.sessionId ?: "local_session"
        currentSeq += 1
        val seq = currentSeq
        viewModelScope.launch {
            repository.saveProgress(
                profileId = profile.id,
                episodeId = episodeId,
                sessionId = sessionId,
                positionSeconds = positionSeconds,
                durationSeconds = durationSeconds,
                watchDeltaSeconds = watchDeltaSeconds,
                updateSequence = seq,
                isIntentionalRestart = isIntentionalRestart
            )
            val updated = repository.getProgressList(profile.id)
            val pending = repository.getPendingProgressCount()
            _uiState.update {
                it.copy(
                    progressList = updated,
                    pendingQueueCount = pending,
                    isBackendOnline = repository.isBackendOnline
                )
            }
        }
    }

    fun setPersonalizationEnabled(enabled: Boolean) {
        val profile = _uiState.value.currentProfile
        viewModelScope.launch {
            val updated = repository.updateProfilePreferences(profile.id, personalizationEnabled = enabled) ?: return@launch
            val recs = repository.getRecommendations(updated)
            _uiState.update { state ->
                state.copy(
                    currentProfile = updated,
                    profiles = state.profiles.map { if (it.id == updated.id) updated else it },
                    recommendations = recs
                )
            }
        }
    }

    fun setTimezone(zoneId: String) {
        val profile = _uiState.value.currentProfile
        viewModelScope.launch {
            repository.preferencesStore.setTimezoneOverride(zoneId)
            val updated = repository.updateProfilePreferences(profile.id, timezoneId = zoneId) ?: return@launch
            _uiState.update { state ->
                state.copy(
                    currentProfile = updated,
                    profiles = state.profiles.map { if (it.id == updated.id) updated else it }
                )
            }
        }
    }

    fun setCaptionsDefault(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setCaptionsDefault(enabled) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setReducedMotion(enabled) }
    }

    fun setSimulateOffline(offline: Boolean) {
        viewModelScope.launch {
            repository.preferencesStore.setSimulateOffline(offline)
            if (!offline) {
                val flushed = repository.flushPendingProgress()
                val progress = repository.getProgressList(_uiState.value.currentProfile.id)
                val pending = repository.getPendingProgressCount()
                _uiState.update {
                    it.copy(
                        progressList = progress,
                        pendingQueueCount = pending,
                        isBackendOnline = repository.isBackendOnline,
                        statusBanner = if (flushed > 0) "Reconnected · Synchronised $flushed queued update(s)" else "Connectivity restored"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isBackendOnline = false,
                        statusBanner = "Offline simulation active · Progress queued locally"
                    )
                }
            }
        }
    }

    fun setWordmarkPrefix(prefix: String) {
        viewModelScope.launch { repository.preferencesStore.setWordmarkPrefix(prefix) }
    }

    fun clearHistory() {
        val profileId = _uiState.value.currentProfile.id
        viewModelScope.launch {
            repository.clearProfileHistory(profileId)
            _uiState.update {
                it.copy(progressList = emptyList(), statusBanner = "Viewing history cleared for ${_uiState.value.currentProfile.name}")
            }
        }
    }

    fun signIn(email: String, password: String) {
        viewModelScope.launch {
            repository.signIn(email, password)
                .onSuccess { session ->
                    _uiState.update { it.copy(authSession = session, statusBanner = "Signed in as ${session.email}") }
                    loadInitialData()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(statusBanner = err.message ?: "Sign-in failed") }
                }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            repository.signOut()
            _uiState.update {
                it.copy(
                    authSession = AuthSession(isSignedIn = false, accountId = "", email = ""),
                    statusBanner = "Signed out securely"
                )
            }
        }
    }

    fun requestRecovery(email: String, onMessage: (String) -> Unit) {
        viewModelScope.launch { onMessage(repository.requestRecovery(email)) }
    }

    fun confirmRecovery(email: String, code: String, newPassword: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch { onResult(repository.confirmRecovery(email, code, newPassword)) }
    }

    fun simulateSubscription(planId: String) {
        viewModelScope.launch {
            val updated = repository.simulateSubscriptionTier(planId)
            _uiState.update {
                it.copy(
                    subscription = updated,
                    statusBanner = "Subscription updated: ${updated.planName}"
                )
            }
        }
    }

    fun setShowProfileSheet(show: Boolean) {
        _uiState.update { it.copy(showProfileSheet = show) }
    }

    fun dismissStatusBanner() {
        _uiState.update { it.copy(statusBanner = null) }
    }
}

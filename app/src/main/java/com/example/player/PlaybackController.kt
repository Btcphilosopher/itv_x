package com.example.player

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.example.data.model.PlaybackSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class QualityCap(val label: String, val maxWidth: Int, val maxHeight: Int) {
    AUTO("Auto (Adaptive)", Int.MAX_VALUE, Int.MAX_VALUE),
    HD_720("Up to 720p", 1280, 720),
    SD_480("Up to 480p", 854, 480),
    LOW_360("Up to 360p", 640, 360)
}

data class SelectableTrack(
    val id: String,
    val label: String,
    val language: String,
    val selected: Boolean
)

data class PlayerTelemetry(
    val startupDelayMs: Long? = null,
    val bufferingCount: Int = 0,
    val errorCount: Int = 0,
    val lastErrorMessage: String? = null
)

data class PlayerUiState(
    val isPrepared: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isLive: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val captionsEnabled: Boolean = false,
    val playbackSpeed: Float = 1.0f,
    val qualityCap: QualityCap = QualityCap.AUTO,
    val audioTracks: List<SelectableTrack> = emptyList(),
    val errorMessage: String? = null,
    val sessionExpired: Boolean = false,
    val telemetry: PlayerTelemetry = PlayerTelemetry()
)

/**
 * Documented Player Ownership Model:
 * - Single ExoPlayer instance owned by VistaXApplication (application/activity lifecycle coordinator)
 *   rather than inside a Composable remember{} block, avoiding duplicate player creation across recomposition.
 * - Handles audio focus & becoming-noisy (headphone unplug) automatically via ExoPlayer AudioAttributes.
 * - Pauses automatically when app enters background (ON_STOP) and preserves position without auto-starting
 *   audible playback on process restoration.
 */
@OptIn(UnstableApi::class)
class PlaybackController(private val context: Context) {

    private val trackSelector = DefaultTrackSelector(context)
    private var exoPlayer: ExoPlayer? = null
    private var prepareStartElapsedMs: Long = 0L
    private var currentSessionId: String? = null
    private var currentMediaUri: String? = null

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    fun getOrCreatePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val created = ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .setAudioAttributes(audioAttrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        created.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        _state.update {
                            it.copy(
                                isBuffering = true,
                                telemetry = it.telemetry.copy(bufferingCount = it.telemetry.bufferingCount + 1)
                            )
                        }
                    }
                    Player.STATE_READY -> {
                        val startupMs = if (!_state.value.isPrepared && prepareStartElapsedMs > 0L) {
                            SystemClock.elapsedRealtime() - prepareStartElapsedMs
                        } else _state.value.telemetry.startupDelayMs
                        _state.update {
                            it.copy(
                                isPrepared = true,
                                isBuffering = false,
                                errorMessage = null,
                                durationMs = created.duration.coerceAtLeast(0L),
                                telemetry = it.telemetry.copy(startupDelayMs = startupMs)
                            )
                        }
                    }
                    Player.STATE_ENDED -> {
                        _state.update { it.copy(isPlaying = false, isBuffering = false) }
                    }
                    Player.STATE_IDLE -> {
                        _state.update { it.copy(isBuffering = false) }
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val audioList = mutableListOf<SelectableTrack>()
                for (group in tracks.groups) {
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            val fmt = group.getTrackFormat(i)
                            audioList.add(
                                SelectableTrack(
                                    id = "${group.hashCode()}_$i",
                                    label = fmt.label ?: fmt.language?.uppercase() ?: "Audio Track ${audioList.size + 1}",
                                    language = fmt.language ?: "en",
                                    selected = group.isTrackSelected(i)
                                )
                            )
                        }
                    }
                }
                if (audioList.isEmpty()) {
                    audioList.add(SelectableTrack("default_en", "English Stereo (AAC)", "en", true))
                }
                _state.update { it.copy(audioTracks = audioList) }
            }

            override fun onPlayerError(error: PlaybackException) {
                val isAuthErr = error.message?.contains("401") == true || error.message?.contains("403") == true
                _state.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        sessionExpired = isAuthErr,
                        errorMessage = if (isAuthErr) {
                            "Playback session expired. Tap Renew & Resume to continue without losing progress."
                        } else {
                            error.localizedMessage ?: "Playback interrupted. Check connection and retry."
                        },
                        telemetry = it.telemetry.copy(
                            errorCount = it.telemetry.errorCount + 1,
                            lastErrorMessage = error.errorCodeName
                        )
                    )
                }
            }
        })

        exoPlayer = created
        return created
    }

    fun loadSession(
        session: PlaybackSession,
        resumePositionMs: Long,
        captionsEnabled: Boolean,
        autoPlay: Boolean
    ) {
        val player = getOrCreatePlayer()
        val isSameTarget = currentSessionId == session.sessionId && currentMediaUri == session.streamUrl
        if (isSameTarget && _state.value.isPrepared) return

        currentSessionId = session.sessionId
        currentMediaUri = session.streamUrl
        prepareStartElapsedMs = SystemClock.elapsedRealtime()

        val subtitleConfigs = if (!session.captionsUrl.isNullOrBlank()) {
            listOf(
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(session.captionsUrl))
                    .setMimeType(MimeTypes.TEXT_VTT)
                    .setLanguage("en")
                    .setLabel("English (CC)")
                    .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                    .build()
            )
        } else {
            emptyList()
        }

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(session.streamUrl))
            .setMimeType(MimeTypes.APPLICATION_M3U8)
            .setSubtitleConfigurations(subtitleConfigs)
            .build()

        val isLive = session.targetType == "channel"
        _state.update {
            it.copy(
                isPrepared = false,
                isBuffering = true,
                isLive = isLive,
                captionsEnabled = captionsEnabled,
                playbackSpeed = if (isLive) 1.0f else it.playbackSpeed,
                errorMessage = null,
                sessionExpired = false,
                durationMs = (session.actualDurationSeconds * 1000L).toLong()
            )
        }

        applyCaptions(captionsEnabled)
        player.setMediaItem(mediaItem)
        if (!isLive && resumePositionMs > 0L) {
            player.seekTo(resumePositionMs)
        }
        if (isLive) {
            player.playbackParameters = PlaybackParameters(1.0f)
        }
        player.prepare()
        player.playWhenReady = autoPlay
    }

    fun pollPosition() {
        val player = exoPlayer ?: return
        _state.update {
            it.copy(
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.takeIf { d -> d > 0L } ?: it.durationMs,
                bufferedPositionMs = player.bufferedPosition.coerceAtLeast(0L),
                isPlaying = player.isPlaying
            )
        }
    }

    fun togglePlayPause() {
        val player = exoPlayer ?: return
        if (player.isPlaying) {
            player.pause()
        } else {
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
            }
            player.play()
        }
    }

    fun pauseForBackground() {
        exoPlayer?.pause()
    }

    fun seekBy(deltaMs: Long) {
        val player = exoPlayer ?: return
        if (_state.value.isLive) return
        val maxDur = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, maxDur)
        player.seekTo(target)
        pollPosition()
    }

    fun seekTo(positionMs: Long) {
        val player = exoPlayer ?: return
        if (_state.value.isLive) return
        player.seekTo(positionMs.coerceAtLeast(0L))
        pollPosition()
    }

    fun setCaptionsEnabled(enabled: Boolean) {
        applyCaptions(enabled)
        _state.update { it.copy(captionsEnabled = enabled) }
    }

    private fun applyCaptions(enabled: Boolean) {
        val builder = trackSelector.buildUponParameters()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled)
        if (enabled) {
            builder.setPreferredTextLanguage("en")
        }
        trackSelector.setParameters(builder)
    }

    fun setQualityCap(cap: QualityCap) {
        val builder = trackSelector.buildUponParameters()
        if (cap == QualityCap.AUTO) {
            builder.clearVideoSizeConstraints()
        } else {
            builder.setMaxVideoSize(cap.maxWidth, cap.maxHeight)
        }
        trackSelector.setParameters(builder)
        _state.update { it.copy(qualityCap = cap) }
    }

    fun setPlaybackSpeed(speed: Float) {
        if (_state.value.isLive) return
        exoPlayer?.playbackParameters = PlaybackParameters(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun selectAudioLanguage(language: String) {
        trackSelector.setParameters(
            trackSelector.buildUponParameters().setPreferredAudioLanguage(language)
        )
    }

    fun simulateExpiredSessionFailure() {
        exoPlayer?.pause()
        _state.update {
            it.copy(
                isPlaying = false,
                sessionExpired = true,
                errorMessage = "Playback session token expired (Demo simulation). Renew access to resume at current position."
            )
        }
    }

    fun simulatePlaybackError() {
        exoPlayer?.pause()
        _state.update {
            it.copy(
                isPlaying = false,
                sessionExpired = false,
                errorMessage = "Stream segment timed out (Demo error state). Tap Retry to recover."
            )
        }
    }

    fun retry() {
        val player = exoPlayer ?: return
        _state.update { it.copy(errorMessage = null, sessionExpired = false, isBuffering = true) }
        player.prepare()
        player.play()
    }

    fun currentPositionSeconds(): Double = (exoPlayer?.currentPosition ?: 0L) / 1000.0
    fun currentDurationSeconds(): Double {
        val d = exoPlayer?.duration ?: 0L
        return if (d > 0L) d / 1000.0 else (_state.value.durationMs / 1000.0).coerceAtLeast(1.0)
    }

    fun release() {
        exoPlayer?.release()
        exoPlayer = null
        currentSessionId = null
        currentMediaUri = null
    }
}

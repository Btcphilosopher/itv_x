package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.example.player.PlaybackController
import com.example.player.QualityCap
import com.example.ui.components.artworkResFor
import com.example.ui.components.formatDurationSeconds
import com.example.ui.theme.AccentLime
import com.example.ui.theme.BorderColor
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.PrimaryText
import com.example.ui.theme.RaisedSurface
import com.example.ui.theme.SecondaryText
import com.example.ui.viewmodel.VistaXViewModel
import kotlinx.coroutines.delay

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    targetType: String,
    targetId: String,
    restartFromZero: Boolean,
    viewModel: VistaXViewModel,
    playbackController: PlaybackController,
    onSelectNextEpisode: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val lifecycleOwner = LocalLifecycleOwner.current

    val appState by viewModel.uiState.collectAsState()
    val playerState by playbackController.state.collectAsState()

    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    var wasRestoredFromProcess by rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var lastSavedPosMs by remember { mutableLongStateOf(0L) }

    val exoPlayer = remember { playbackController.getOrCreatePlayer() }

    // Trigger authorization & media loading for the requested target
    LaunchedEffect(targetType, targetId, restartFromZero) {
        val autoPlay = !wasRestoredFromProcess
        wasRestoredFromProcess = true
        if (targetType == "channel") {
            viewModel.prepareChannelPlayback(targetId) { session ->
                playbackController.loadSession(
                    session = session,
                    resumePositionMs = 0L,
                    captionsEnabled = appState.preferences.captionsDefault,
                    autoPlay = autoPlay
                )
            }
        } else {
            viewModel.prepareEpisodePlayback(targetId, restartFromZero) { session, resumeMs ->
                playbackController.loadSession(
                    session = session,
                    resumePositionMs = resumeMs,
                    captionsEnabled = appState.preferences.captionsDefault,
                    autoPlay = autoPlay
                )
                if (restartFromZero && resumeMs == 0L) {
                    viewModel.recordPlaybackProgress(
                        episodeId = targetId,
                        positionSeconds = 0.0,
                        durationSeconds = session.actualDurationSeconds,
                        watchDeltaSeconds = 0.0,
                        isIntentionalRestart = true
                    )
                }
            }
        }
    }

    // Lifecycle observer: pause playback on backgrounding (ON_STOP) & flush progress
    DisposableEffect(lifecycleOwner, targetType, targetId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                playbackController.pauseForBackground()
                if (targetType == "episode" && playerState.isPrepared) {
                    val posSec = playbackController.currentPositionSeconds()
                    val durSec = playbackController.currentDurationSeconds()
                    viewModel.recordPlaybackProgress(targetId, posSec, durSec, 1.0)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (targetType == "episode" && playerState.isPrepared) {
                val posSec = playbackController.currentPositionSeconds()
                val durSec = playbackController.currentDurationSeconds()
                viewModel.recordPlaybackProgress(targetId, posSec, durSec, 1.0)
            }
            playbackController.pauseForBackground()
        }
    }

    // Fullscreen system orientation & system bars handling
    DisposableEffect(isFullscreen) {
        if (activity != null) {
            val window = activity.window
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (activity != null && isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Periodic poll & 5s progress checkpoint
    LaunchedEffect(targetType, targetId) {
        while (true) {
            playbackController.pollPosition()
            if (targetType == "episode" && playerState.isPlaying && playerState.isPrepared) {
                val curMs = (playbackController.currentPositionSeconds() * 1000).toLong()
                if (kotlin.math.abs(curMs - lastSavedPosMs) >= 4000L) {
                    lastSavedPosMs = curMs
                    viewModel.recordPlaybackProgress(
                        episodeId = targetId,
                        positionSeconds = playbackController.currentPositionSeconds(),
                        durationSeconds = playbackController.currentDurationSeconds(),
                        watchDeltaSeconds = 4.0
                    )
                }
            }
            delay(500L)
        }
    }

    BackHandler {
        if (isFullscreen) {
            isFullscreen = false
        } else {
            onBack()
        }
    }

    val episode = appState.activeEpisode
        ?: appState.programmes.flatMap { it.episodes }.find { it.id == targetId }
    val programme = episode?.let { ep -> appState.programmes.find { it.id == ep.seriesId } }
    val channel = appState.activeChannel
        ?: appState.channels.find { it.id == targetId }

    val durationSec = (playerState.durationMs / 1000.0).coerceAtLeast(1.0)
    val positionSec = (playerState.positionMs / 1000.0).coerceIn(0.0, durationSec)

    val showSkipIntro = episode?.introStartSeconds != null &&
        episode.introEndSeconds != null &&
        positionSec in episode.introStartSeconds..episode.introEndSeconds &&
        !playerState.isLive

    val upNextEpisodes = if (programme != null && episode != null) {
        programme.episodes.filter { it.episodeNumber > episode.episodeNumber && it.isAvailable }
    } else emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        // Portrait Top Bar (hidden in fullscreen)
        if (!isFullscreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("player_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = PrimaryText
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Cast intentionally unavailable until real Cast integration works
                    IconButton(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.testTag("cast_unavailable_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cast,
                            contentDescription = "Cast unavailable in demo",
                            tint = SecondaryText.copy(alpha = 0.35f)
                        )
                    }
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("player_more_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreHoriz,
                            contentDescription = "Playback settings",
                            tint = PrimaryText
                        )
                    }
                }
            }
        }

        // Video Viewport (16:9 in portrait, full-bleed in landscape)
        val viewportModifier = if (isFullscreen) {
            Modifier.fillMaxSize()
        } else {
            Modifier
                .fillMaxWidth()
                .height(232.dp)
        }

        Box(
            modifier = viewportModifier
                .background(Color.Black)
                .clickable { controlsVisible = !controlsVisible }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Auth failure / Playback error / Expired session overlay
            val activeError = appState.playbackAuthError ?: playerState.errorMessage
            if (activeError != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(DarkBackground.copy(alpha = 0.9f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = activeError,
                            color = PrimaryText,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(12.dp))
                        if (playerState.sessionExpired) {
                            Button(
                                onClick = {
                                    viewModel.renewActiveSession(playerState.positionMs) { renewed, resumeMs ->
                                        playbackController.loadSession(
                                            session = renewed,
                                            resumePositionMs = resumeMs,
                                            captionsEnabled = playerState.captionsEnabled,
                                            autoPlay = true
                                        )
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = DarkBackground),
                                modifier = Modifier.testTag("renew_session_button")
                            ) {
                                Text("Renew & Resume", fontWeight = FontWeight.Bold)
                            }
                        } else if (appState.playbackAuthError == null) {
                            Button(
                                onClick = { playbackController.retry() },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentLime, contentColor = DarkBackground),
                                modifier = Modifier.testTag("retry_playback_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Retry", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                // Controls Overlay
                if (controlsVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(DarkBackground.copy(alpha = 0.35f))
                    ) {
                        if (isFullscreen) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(onClick = { isFullscreen = false }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Exit fullscreen", tint = PrimaryText)
                                }
                                IconButton(onClick = { showSettingsSheet = true }) {
                                    Icon(Icons.Default.MoreHoriz, contentDescription = "Settings", tint = PrimaryText)
                                }
                            }
                        }

                        // Center transport controls
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (!playerState.isLive) {
                                IconButton(
                                    onClick = { playbackController.seekBy(-10_000L) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(DarkBackground.copy(alpha = 0.5f))
                                        .testTag("seek_back_10")
                                ) {
                                    Icon(Icons.Default.Replay10, contentDescription = "Seek back 10 seconds", tint = PrimaryText, modifier = Modifier.size(30.dp))
                                }
                            }

                            IconButton(
                                onClick = { playbackController.togglePlayPause() },
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(DarkBackground.copy(alpha = 0.6f))
                                    .testTag("play_pause_button")
                            ) {
                                if (playerState.isBuffering) {
                                    CircularProgressIndicator(color = AccentLime, modifier = Modifier.size(28.dp))
                                } else {
                                    Icon(
                                        imageVector = if (playerState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                                        tint = PrimaryText,
                                        modifier = Modifier.size(36.dp)
                                    )
                                }
                            }

                            if (!playerState.isLive) {
                                IconButton(
                                    onClick = { playbackController.seekBy(10_000L) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(DarkBackground.copy(alpha = 0.5f))
                                        .testTag("seek_forward_10")
                                ) {
                                    Icon(Icons.Default.Forward10, contentDescription = "Seek forward 10 seconds", tint = PrimaryText, modifier = Modifier.size(30.dp))
                                }
                            }
                        }

                        // Skip intro pill ONLY when actual intro markers exist and playhead is inside window
                        if (showSkipIntro) {
                            Button(
                                onClick = {
                                    val endMs = ((episode?.introEndSeconds ?: 4.5) * 1000L).toLong()
                                    playbackController.seekTo(endMs)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = DarkSurface.copy(alpha = 0.9f), contentColor = AccentLime),
                                border = BorderStroke(1.dp, AccentLime),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 14.dp, bottom = 56.dp)
                                    .testTag("skip_intro_button")
                            ) {
                                Text("Skip intro", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }

                        if (isFullscreen) {
                            PlayerScrubberBar(
                                isLive = playerState.isLive,
                                positionSec = positionSec,
                                durationSec = durationSec,
                                captionsEnabled = playerState.captionsEnabled,
                                isFullscreen = true,
                                onSeek = { playbackController.seekTo((it * 1000).toLong()) },
                                onToggleCaptions = { playbackController.setCaptionsEnabled(!playerState.captionsEnabled) },
                                onToggleFullscreen = { isFullscreen = false },
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }

        // Portrait Scrubber Bar + Episode Info + Up Next (matching mockup)
        if (!isFullscreen) {
            PlayerScrubberBar(
                isLive = playerState.isLive,
                positionSec = positionSec,
                durationSec = durationSec,
                captionsEnabled = playerState.captionsEnabled,
                isFullscreen = false,
                onSeek = { playbackController.seekTo((it * 1000).toLong()) },
                onToggleCaptions = { playbackController.setCaptionsEnabled(!playerState.captionsEnabled) },
                onToggleFullscreen = { isFullscreen = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("player_info_list")
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "player_metadata_card") {
                    Surface(
                        color = DarkSurface,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BorderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = channel?.let { "${it.displayName} · ${it.nowPlaying}" }
                                    ?: episode?.title?.substringAfter(". ")
                                    ?: "Playback",
                                style = MaterialTheme.typography.titleLarge,
                                color = PrimaryText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (channel != null) {
                                    "${channel.badge} · Health: ${channel.healthState}"
                                } else {
                                    "${programme?.title ?: "VistaX"} · Series ${episode?.seasonNumber ?: 1}, Episode ${episode?.episodeNumber ?: 1}"
                                },
                                color = SecondaryText,
                                fontSize = 13.sp
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = episode?.synopsis ?: "Continuous Demo live HLS channel stream.",
                                color = SecondaryText,
                                fontSize = 14.sp
                            )
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = RaisedSurface,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = appState.activeSession?.provenanceLabel
                                        ?: "Authorised test footage · Multi-rendition HLS (${playerState.qualityCap.label})",
                                    color = AccentLime,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            appState.activeSession?.adCueLabel?.let { adLabel ->
                                Spacer(Modifier.height(8.dp))
                                Surface(
                                    color = DarkBackground,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, BorderColor)
                                ) {
                                    Text(
                                        text = "$adLabel (Free tier · non-commercial)",
                                        color = SecondaryText,
                                        fontSize = 11.sp,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (upNextEpisodes.isNotEmpty()) {
                    item(key = "up_next_header") {
                        Text(
                            text = "Up next",
                            style = MaterialTheme.typography.titleLarge,
                            color = PrimaryText,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(upNextEpisodes, key = { it.id }) { nextEp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(DarkSurface)
                                .border(1.dp, BorderColor, RoundedCornerShape(14.dp))
                                .clickable { onSelectNextEpisode(nextEp.id) }
                                .padding(10.dp)
                                .testTag("up_next_${nextEp.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = artworkResFor(nextEp.thumbnailKey)),
                                contentDescription = nextEp.title,
                                modifier = Modifier
                                    .width(116.dp)
                                    .height(68.dp)
                                    .clip(RoundedCornerShape(8.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nextEp.title,
                                    color = PrimaryText,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${programme?.title ?: ""} · S${nextEp.seasonNumber}, E${nextEp.episodeNumber}",
                                    color = SecondaryText,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "${nextEp.actualDurationSeconds.toInt()}s reel · ${nextEp.editorialDurationMinutes} min",
                                    color = SecondaryText,
                                    fontSize = 11.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(AccentLime),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Play next", tint = DarkBackground)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            containerColor = DarkSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Playback Options", color = PrimaryText, fontWeight = FontWeight.Bold, fontSize = 18.sp)

                // Quality cap
                Text("Streaming Quality", color = SecondaryText, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QualityCap.entries.forEach { cap ->
                        val active = playerState.qualityCap == cap
                        OutlinedButton(
                            onClick = { playbackController.setQualityCap(cap) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (active) AccentLime else RaisedSurface,
                                contentColor = if (active) DarkBackground else PrimaryText
                            ),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(cap.label.substringBefore(" "), fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }

                // Speed (VOD only)
                if (!playerState.isLive) {
                    Text("Playback Speed", color = SecondaryText, fontSize = 12.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0.5f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                            val active = playerState.playbackSpeed == spd
                            OutlinedButton(
                                onClick = { playbackController.setPlaybackSpeed(spd) },
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = if (active) AccentLime else RaisedSurface,
                                    contentColor = if (active) DarkBackground else PrimaryText
                                ),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("${spd}x", fontSize = 11.sp)
                            }
                        }
                    }
                }

                // Audio tracks
                Text("Audio Tracks", color = SecondaryText, fontSize = 12.sp)
                playerState.audioTracks.forEach { track ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(RaisedSurface)
                            .clickable { playbackController.selectAudioLanguage(track.language) }
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(track.label, color = PrimaryText, fontSize = 13.sp)
                        if (track.selected) Text("Active", color = AccentLime, fontSize = 12.sp)
                    }
                }

                // Telemetry & Demo Resilience Triggers
                val tel = playerState.telemetry
                Text(
                    text = "Player Telemetry · Startup: ${tel.startupDelayMs ?: 0}ms · Rebuffers: ${tel.bufferingCount} · Errors: ${tel.errorCount}",
                    color = SecondaryText,
                    fontSize = 11.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            playbackController.simulateExpiredSessionFailure()
                        },
                        modifier = Modifier.weight(1f).testTag("sim_expired_session")
                    ) {
                        Text("Simulate Expiry", fontSize = 11.sp, color = PrimaryText)
                    }
                    OutlinedButton(
                        onClick = {
                            showSettingsSheet = false
                            playbackController.simulatePlaybackError()
                        },
                        modifier = Modifier.weight(1f).testTag("sim_playback_error")
                    ) {
                        Text("Simulate Error", fontSize = 11.sp, color = PrimaryText)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun PlayerScrubberBar(
    isLive: Boolean,
    positionSec: Double,
    durationSec: Double,
    captionsEnabled: Boolean,
    isFullscreen: Boolean,
    onSeek: (Double) -> Unit,
    onToggleCaptions: () -> Unit,
    onToggleFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        if (!isLive) {
            Slider(
                value = positionSec.toFloat().coerceIn(0f, durationSec.toFloat()),
                onValueChange = { onSeek(it.toDouble()) },
                valueRange = 0f..durationSec.toFloat().coerceAtLeast(1f),
                colors = SliderDefaults.colors(
                    thumbColor = AccentLime,
                    activeTrackColor = AccentLime,
                    inactiveTrackColor = BorderColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .testTag("player_scrubber")
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLive) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(AccentLime))
                    Text("DEMO LIVE", color = AccentLime, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Text(
                    text = "${formatDurationSeconds(positionSec)} / ${formatDurationSeconds(durationSec)}",
                    color = PrimaryText,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onToggleCaptions,
                    modifier = Modifier.testTag("captions_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.ClosedCaption,
                        contentDescription = if (captionsEnabled) "Disable captions" else "Enable captions",
                        tint = if (captionsEnabled) AccentLime else PrimaryText
                    )
                }
                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Default.FullscreenExit else Icons.Default.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen",
                        tint = PrimaryText
                    )
                }
            }
        }
    }
}

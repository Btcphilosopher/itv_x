package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Episode
import com.example.data.model.PlaybackProgress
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

@Composable
fun DetailScreen(
    programmeId: String,
    viewModel: VistaXViewModel,
    onBack: () -> Unit,
    onPlayEpisode: (episodeId: String, restartFromZero: Boolean) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val programme = state.programmes.find { it.id == programmeId }

    if (programme == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = AccentLime)
        }
        return
    }

    var selectedTab by remember { mutableStateOf("Episodes") }
    var selectedSeasonNum by remember(programme.id) {
        mutableIntStateOf(programme.seasons.firstOrNull()?.seasonNumber ?: 1)
    }

    val isInWatchlist = programme.id in state.watchlistIds
    val activeSeason = programme.seasons.find { it.seasonNumber == selectedSeasonNum }
    val seasonEpisodes = activeSeason?.episodes ?: programme.episodes

    // Determine primary CTA ("Resume S1 E1 · 00:12" vs "Watch episode 1")
    val latestProgress = state.progressList.firstOrNull { prog ->
        programme.episodes.any { it.id == prog.episodeId }
    }
    val primaryEpisode = programme.episodes.find { it.id == latestProgress?.episodeId }
        ?: programme.episodes.firstOrNull { it.isAvailable }
        ?: programme.episodes.firstOrNull()

    val primaryCtaLabel = if (latestProgress != null && latestProgress.positionSeconds > 1.0 && primaryEpisode != null) {
        "Resume S${primaryEpisode.seasonNumber} E${primaryEpisode.episodeNumber} · ${formatDurationSeconds(latestProgress.positionSeconds)}"
    } else if (primaryEpisode != null) {
        "Watch episode ${primaryEpisode.episodeNumber}"
    } else {
        "Unavailable"
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("detail_list")
            .background(DarkBackground)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(bottom = 48.dp)
    ) {
        // Hero Artwork + Back Button
        item(key = "detail_hero") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
            ) {
                Image(
                    painter = painterResource(id = artworkResFor(programme.heroImageKey)),
                    contentDescription = programme.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to DarkBackground.copy(alpha = 0.5f),
                                0.45f to Color.Transparent,
                                1.0f to DarkBackground
                            )
                        )
                )
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .statusBarsPadding()
                        .padding(12.dp)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(DarkBackground.copy(alpha = 0.55f))
                        .testTag("detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = PrimaryText
                    )
                }
            }
        }

        // Title, Metadata, Synopsis, Action Buttons
        item(key = "detail_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
            ) {
                Text(
                    text = programme.title,
                    style = MaterialTheme.typography.headlineLarge,
                    color = PrimaryText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 30.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${programme.genre} · ${programme.totalEpisodes} episodes",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SecondaryText
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = programme.synopsis,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PrimaryText.copy(alpha = 0.88f)
                )
                Spacer(Modifier.height(18.dp))

                if (primaryEpisode != null) {
                    Button(
                        onClick = { onPlayEpisode(primaryEpisode.id, false) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentLime,
                            contentColor = DarkBackground
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("watch_episode_1_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(primaryCtaLabel, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                }

                OutlinedButton(
                    onClick = { viewModel.toggleWatchlist(programme.id) },
                    border = BorderStroke(1.dp, BorderColor),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = DarkSurface.copy(alpha = 0.55f),
                        contentColor = PrimaryText
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("my_list_action_button")
                ) {
                    Icon(
                        imageVector = if (isInWatchlist) Icons.Default.Check else Icons.Default.Add,
                        contentDescription = null,
                        tint = if (isInWatchlist) AccentLime else PrimaryText
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isInWatchlist) "In My list" else "My list",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    )
                }

                Spacer(Modifier.height(22.dp))

                // Tabs: Episodes | Details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp)
                ) {
                    listOf("Episodes", "Details").forEach { tab ->
                        val active = selectedTab == tab
                        Column(
                            modifier = Modifier
                                .clickable { selectedTab = tab }
                                .padding(bottom = 8.dp)
                                .testTag("tab_${tab.lowercase()}")
                        ) {
                            Text(
                                text = tab,
                                color = if (active) PrimaryText else SecondaryText,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 16.sp
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(72.dp)
                                    .height(3.dp)
                                    .background(if (active) AccentLime else Color.Transparent)
                            )
                        }
                    }
                }
                HorizontalDivider(thickness = 0.5.dp, color = BorderColor)
                Spacer(Modifier.height(14.dp))

                if (selectedTab == "Episodes" && programme.seasons.size > 1) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(bottom = 12.dp)
                    ) {
                        items(programme.seasons, key = { it.id }) { season ->
                            val active = season.seasonNumber == selectedSeasonNum
                            FilterChip(
                                selected = active,
                                onClick = { selectedSeasonNum = season.seasonNumber },
                                label = { Text(season.title) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentLime,
                                    selectedLabelColor = DarkBackground,
                                    containerColor = RaisedSurface,
                                    labelColor = SecondaryText
                                ),
                                modifier = Modifier.testTag("season_chip_${season.seasonNumber}")
                            )
                        }
                    }
                }
            }
        }

        if (selectedTab == "Episodes") {
            items(seasonEpisodes, key = { it.id }) { episode ->
                val saved = state.progressList.find { it.episodeId == episode.id }
                EpisodeRow(
                    episode = episode,
                    savedProgress = saved,
                    isPremiumAccount = state.subscription.tier == "premium",
                    onPlay = { restart -> onPlayEpisode(episode.id, restart) }
                )
            }
        } else {
            item(key = "details_tab_content") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "About ${programme.title}",
                        color = PrimaryText,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Text(programme.synopsis, color = SecondaryText, style = MaterialTheme.typography.bodyLarge)
                    HorizontalDivider(color = BorderColor, modifier = Modifier.padding(vertical = 4.dp))
                    DetailMetaLine("Genre", programme.genre)
                    DetailMetaLine("Collections", programme.collections.joinToString(" · "))
                    DetailMetaLine("Profile eligibility", if (programme.isKidsEligible) "All profiles (including Kids)" else "Standard profiles")
                    DetailMetaLine("Media provenance", "Authorised synthetic multi-rendition HLS (720p / 480p / 360p) + WebVTT")
                    Surface(
                        color = DarkSurface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, BorderColor)
                    ) {
                        Text(
                            text = state.brandConfig.conceptNotice,
                            color = AccentLime,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(
    episode: Episode,
    savedProgress: PlaybackProgress?,
    isPremiumAccount: Boolean,
    onPlay: (restartFromZero: Boolean) -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val lockedPremium = episode.requiresPremium && !isPremiumAccount
    val canPlay = episode.isAvailable && !lockedPremium

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onPlay(false) }
            .padding(horizontal = 18.dp, vertical = 10.dp)
            .testTag("episode_item_${episode.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(126.dp)
                .height(74.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, BorderColor, RoundedCornerShape(8.dp))
        ) {
            Image(
                painter = painterResource(id = artworkResFor(episode.thumbnailKey)),
                contentDescription = episode.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = if (canPlay) 1f else 0.45f
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(DarkBackground.copy(alpha = 0.72f))
                    .border(1.dp, PrimaryText, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (canPlay) Icons.Default.PlayArrow else Icons.Default.Lock,
                    contentDescription = if (canPlay) "Play ${episode.title}" else "Unavailable",
                    tint = if (canPlay) PrimaryText else AccentLime,
                    modifier = Modifier.size(15.dp)
                )
            }
            if (savedProgress != null && savedProgress.durationSeconds > 0) {
                val frac = (savedProgress.positionSeconds / savedProgress.durationSeconds).toFloat().coerceIn(0.05f, 1f)
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .align(Alignment.BottomCenter),
                    color = AccentLime,
                    trackColor = BorderColor
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = episode.title,
                color = if (canPlay) PrimaryText else SecondaryText,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            val actualStr = if (episode.actualDurationSeconds > 0) {
                "${episode.actualDurationSeconds.toInt()}s reel · Listed ${episode.editorialDurationMinutes} min"
            } else {
                "Media pending"
            }
            Text(text = actualStr, color = SecondaryText, fontSize = 12.sp)
            if (!episode.isAvailable) {
                Text(
                    text = episode.unavailableReason ?: "Unavailable",
                    color = Color(0xFFFF8A80),
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (lockedPremium) {
                Text(
                    text = "Premium Sandbox required",
                    color = AccentLime,
                    fontSize = 11.sp
                )
            } else if (savedProgress != null) {
                Text(
                    text = if (savedProgress.completionState == "completed") "Watched" else "Paused at ${formatDurationSeconds(savedProgress.positionSeconds)}",
                    color = AccentLime,
                    fontSize = 11.sp
                )
            }
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("episode_menu_${episode.id}")
            ) {
                Icon(Icons.Default.MoreHoriz, contentDescription = "Episode options", tint = SecondaryText)
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = RaisedSurface
            ) {
                DropdownMenuItem(
                    text = { Text("Play / Resume", color = PrimaryText) },
                    onClick = {
                        menuExpanded = false
                        onPlay(false)
                    }
                )
                DropdownMenuItem(
                    text = { Text("Restart from beginning", color = AccentLime) },
                    onClick = {
                        menuExpanded = false
                        onPlay(true)
                    }
                )
            }
        }
    }
}

@Composable
private fun DetailMetaLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = SecondaryText, fontSize = 13.sp)
        Spacer(Modifier.width(12.dp))
        Text(value, color = PrimaryText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

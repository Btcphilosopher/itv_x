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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.ProfileAvatarChip
import com.example.ui.components.artworkResFor
import com.example.ui.theme.AccentLime
import com.example.ui.theme.BorderColor
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.PrimaryText
import com.example.ui.theme.RaisedSurface
import com.example.ui.theme.SecondaryText
import com.example.ui.viewmodel.VistaXViewModel

private val GENRE_FILTERS = listOf("All", "Drama", "Mystery", "Comedy", "Documentary", "Factual")

@Composable
fun SearchScreen(
    viewModel: VistaXViewModel,
    onNavigateDetail: (String) -> Unit,
    onPlayEpisode: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Search",
                style = MaterialTheme.typography.headlineLarge,
                color = PrimaryText,
                fontWeight = FontWeight.Bold
            )
            ProfileAvatarChip(
                name = state.currentProfile.name,
                isKids = state.currentProfile.isKids,
                onClick = { viewModel.setShowProfileSheet(true) }
            )
        }

        if (!state.isBackendOnline || state.preferences.simulateOffline) {
            Surface(
                color = DarkSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, BorderColor),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Offline browsing · Searching cached catalogue",
                    color = SecondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = { viewModel.updateSearchQuery(it) },
            placeholder = { Text("Search programmes, episodes, genres...", color = SecondaryText) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SecondaryText) },
            trailingIcon = {
                if (state.searchQuery.isNotBlank()) {
                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                        Icon(Icons.Default.Clear, contentDescription = "Clear search", tint = SecondaryText)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentLime,
                unfocusedBorderColor = BorderColor,
                focusedTextColor = PrimaryText,
                unfocusedTextColor = PrimaryText,
                cursorColor = AccentLime,
                focusedContainerColor = DarkSurface,
                unfocusedContainerColor = DarkSurface
            ),
            shape = RoundedCornerShape(12.dp),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 8.dp)
                .testTag("search_input")
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(GENRE_FILTERS, key = { it }) { genre ->
                val active = state.selectedGenre == genre
                FilterChip(
                    selected = active,
                    onClick = { viewModel.selectSearchGenre(genre) },
                    label = { Text(genre) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentLime,
                        selectedLabelColor = DarkBackground,
                        containerColor = RaisedSurface,
                        labelColor = SecondaryText
                    ),
                    modifier = Modifier.testTag("genre_chip_${genre.lowercase()}")
                )
            }
        }

        when {
            state.isSearching -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = AccentLime)
                }
            }
            state.searchError != null -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.searchError ?: "Search unavailable", color = SecondaryText)
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = { viewModel.updateSearchQuery(state.searchQuery) }) {
                            Text("Retry", color = AccentLime)
                        }
                    }
                }
            }
            state.searchProgrammes.isEmpty() && state.searchEpisodes.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No programmes or episodes match \"${state.searchQuery}\"",
                        color = SecondaryText,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.searchQuery.isBlank() && state.selectedGenre == "All") {
                        item(key = "recently_added_header") {
                            Text(
                                text = "Recently Added & Editorial Picks",
                                color = PrimaryText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }
                    items(state.searchProgrammes, key = { "sp_${it.id}" }) { programme ->
                        Card(
                            onClick = { onNavigateDetail(programme.id) },
                            colors = CardDefaults.cardColors(containerColor = DarkSurface),
                            border = BorderStroke(1.dp, BorderColor),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_result_${programme.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(88.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = painterResource(id = artworkResFor(programme.heroImageKey)),
                                    contentDescription = programme.title,
                                    modifier = Modifier
                                        .width(126.dp)
                                        .fillMaxHeight(),
                                    contentScale = ContentScale.Crop
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 14.dp)
                                ) {
                                    Text(
                                        text = programme.title,
                                        color = PrimaryText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = "${programme.genre} · ${programme.totalEpisodes} episodes",
                                        color = SecondaryText,
                                        fontSize = 12.sp
                                    )
                                    if (!programme.isAvailable) {
                                        Text(
                                            text = programme.unavailableReason ?: "Unavailable",
                                            color = AccentLime,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (state.searchEpisodes.isNotEmpty()) {
                        item(key = "episode_hits_header") {
                            Text(
                                text = "Matching Episodes",
                                color = PrimaryText,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                        }
                        items(state.searchEpisodes, key = { "ep_${it.id}" }) { ep ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(RaisedSurface)
                                    .border(1.dp, BorderColor, RoundedCornerShape(10.dp))
                                    .clickable { onPlayEpisode(ep.id) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(ep.title, color = PrimaryText, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text(
                                        "${ep.actualDurationSeconds.toInt()}s test reel · S${ep.seasonNumber} E${ep.episodeNumber}",
                                        color = SecondaryText,
                                        fontSize = 12.sp
                                    )
                                }
                                Icon(Icons.Default.PlayArrow, contentDescription = "Play ${ep.title}", tint = AccentLime)
                            }
                        }
                    }
                }
            }
        }
    }
}

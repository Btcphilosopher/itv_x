package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Programme
import com.example.ui.components.BrandWordmark
import com.example.ui.components.ConceptNoticeFooter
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
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    viewModel: VistaXViewModel,
    onNavigateDetail: (String) -> Unit,
    onWatchNow: (Programme) -> Unit,
    onNavigateSearch: () -> Unit,
    onNavigateLiveChannel: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()

    if (state.isLoading && state.programmes.isEmpty()) {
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

    val featured = state.featuredProgrammes
    val pagerState = rememberPagerState(pageCount = { featured.size.coerceAtLeast(1) })

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
    ) {
        val heroHeight = if (maxWidth >= 600.dp) 460.dp else 430.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_feed_list")
                .background(
                    Brush.verticalGradient(
                        colors = listOf(DarkBackground, Color(0xFF160E21), DarkBackground)
                    )
                ),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            // Featured Hero Carousel (Manually navigable, no audible autoplay)
            if (featured.isNotEmpty()) {
                item(key = "hero_carousel") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(heroHeight)
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val prog = featured[page]
                            val isSaved = prog.id in state.watchlistIds
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clickable { onNavigateDetail(prog.id) }
                                    .testTag("hero_banner_${prog.id}")
                            ) {
                                Image(
                                    painter = painterResource(id = artworkResFor(prog.heroImageKey)),
                                    contentDescription = "${prog.title} featured artwork",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                0.0f to DarkBackground.copy(alpha = 0.55f),
                                                0.35f to Color.Transparent,
                                                0.68f to DarkBackground.copy(alpha = 0.72f),
                                                1.0f to DarkBackground
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .fillMaxWidth()
                                        .padding(start = 18.dp, end = 18.dp, bottom = 32.dp)
                                ) {
                                    if (prog.badge.isNotBlank()) {
                                        Text(
                                            text = prog.badge,
                                            color = AccentLime,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.4.sp
                                        )
                                        Spacer(Modifier.height(4.dp))
                                    }
                                    Text(
                                        text = prog.title.uppercase(),
                                        style = MaterialTheme.typography.displayLarge,
                                        color = PrimaryText,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 34.sp,
                                        lineHeight = 36.sp
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = prog.tagline.ifBlank { prog.synopsis },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = PrimaryText.copy(alpha = 0.92f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Button(
                                            onClick = { onWatchNow(prog) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = AccentLime,
                                                contentColor = DarkBackground
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("watch_now_button")
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text("Watch now", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { viewModel.toggleWatchlist(prog.id) },
                                            border = BorderStroke(1.dp, BorderColor),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                containerColor = DarkSurface.copy(alpha = 0.85f),
                                                contentColor = PrimaryText
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(0.dp),
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("watchlist_hero_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isSaved) Icons.Default.Check else Icons.Default.Add,
                                                contentDescription = if (isSaved) "Remove from My list" else "Add to My list",
                                                tint = if (isSaved) AccentLime else PrimaryText
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Top overlay bar matching mockup
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BrandWordmark(config = state.brandConfig)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = onNavigateSearch,
                                    modifier = Modifier.testTag("search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search",
                                        tint = PrimaryText
                                    )
                                }
                                ProfileAvatarChip(
                                    name = state.currentProfile.name,
                                    isKids = state.currentProfile.isKids,
                                    onClick = { viewModel.setShowProfileSheet(true) },
                                    modifier = Modifier.testTag("profile_button")
                                )
                            }
                        }

                        // Accessible pager dots
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(featured.size) { idx ->
                                val active = pagerState.currentPage == idx
                                Box(
                                    modifier = Modifier
                                        .size(if (active) 8.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(if (active) AccentLime else PrimaryText.copy(alpha = 0.35f))
                                        .clickable {
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        }
                                        .semantics {
                                            contentDescription = "Featured item ${idx + 1} of ${featured.size}"
                                        }
                                )
                            }
                        }
                    }
                }
            }

            // Live now section
            item(key = "live_now_section") {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Text(
                        text = "Live now",
                        style = MaterialTheme.typography.titleLarge,
                        color = PrimaryText,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 18.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.channels, key = { it.id }) { channel ->
                            Box(
                                modifier = Modifier
                                    .width(96.dp)
                                    .height(74.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        Brush.verticalGradient(listOf(RaisedSurface, DarkSurface))
                                    )
                                    .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                                    .clickable { onNavigateLiveChannel(channel.id) }
                                    .padding(8.dp)
                                    .testTag("channel_${channel.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = channel.displayName,
                                        color = PrimaryText,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 20.sp
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(AccentLime)
                                        )
                                        Text(
                                            text = channel.badge,
                                            color = SecondaryText,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Continue watching (ONLY shown when selected profile has history)
            val continueEntries = state.progressList.mapNotNull { prog ->
                val ep = state.programmes.flatMap { it.episodes }.find { it.id == prog.episodeId }
                val series = state.programmes.find { it.id == ep?.seriesId }
                if (ep != null && series != null) Triple(prog, series, ep) else null
            }
            if (continueEntries.isNotEmpty()) {
                item(key = "continue_watching_section") {
                    Column(modifier = Modifier.padding(top = 22.dp)) {
                        Text(
                            text = "Continue watching",
                            style = MaterialTheme.typography.titleLarge,
                            color = PrimaryText,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 18.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 18.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(continueEntries, key = { it.first.episodeId }) { (prog, series, ep) ->
                                val fraction = if (prog.durationSeconds > 0) {
                                    (prog.positionSeconds / prog.durationSeconds).toFloat().coerceIn(0.05f, 1f)
                                } else 0.3f
                                Box(
                                    modifier = Modifier
                                        .width(196.dp)
                                        .height(114.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                                        .clickable { onNavigateDetail(series.id) }
                                        .testTag("continue_item_${ep.id}")
                                ) {
                                    Image(
                                        painter = painterResource(id = artworkResFor(ep.thumbnailKey)),
                                        contentDescription = "${series.title} ${ep.title}",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, DarkBackground.copy(alpha = 0.86f))
                                                )
                                            )
                                    )
                                    Row(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(start = 10.dp, end = 10.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryText.copy(alpha = 0.22f))
                                                .border(1.dp, PrimaryText, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.PlayArrow,
                                                contentDescription = null,
                                                tint = PrimaryText,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                        Text(
                                            text = series.title,
                                            color = PrimaryText,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp)
                                            .align(Alignment.BottomCenter),
                                        color = AccentLime,
                                        trackColor = BorderColor
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recommended for you
            item(key = "recommended_section") {
                ProgrammeCarouselSection(
                    title = if (state.currentProfile.personalizationEnabled) {
                        "Picked for ${state.currentProfile.name}"
                    } else {
                        "Popular Collections (Personalisation Off)"
                    },
                    programmes = state.recommendations,
                    onProgrammeClick = onNavigateDetail
                )
            }

            // Editorial Collection: Manchester & Northern Stories
            val northern = state.programmes.filter { "Manchester & Northern Stories" in it.collections }
            if (northern.isNotEmpty()) {
                item(key = "northern_section") {
                    ProgrammeCarouselSection(
                        title = "Manchester & Northern Stories",
                        programmes = northern,
                        onProgrammeClick = onNavigateDetail
                    )
                }
            }

            // Discreet Independent Design Concept Footer
            item(key = "concept_footer") {
                ConceptNoticeFooter(
                    notice = state.brandConfig.conceptNotice,
                    isBackendOnline = state.isBackendOnline,
                    pendingQueueCount = state.pendingQueueCount
                )
            }
        }
    }
}

@Composable
private fun ProgrammeCarouselSection(
    title: String,
    programmes: List<Programme>,
    onProgrammeClick: (String) -> Unit
) {
    Column(modifier = Modifier.padding(top = 24.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = PrimaryText,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 18.dp)
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(programmes, key = { "${title}_${it.id}" }) { programme ->
                Card(
                    onClick = { onProgrammeClick(programme.id) },
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    modifier = Modifier
                        .width(156.dp)
                        .testTag("programme_card_${programme.id}")
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, BorderColor, RoundedCornerShape(12.dp))
                        ) {
                            Image(
                                painter = painterResource(id = artworkResFor(programme.heroImageKey)),
                                contentDescription = programme.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            if (!programme.isAvailable) {
                                Surface(
                                    color = DarkBackground.copy(alpha = 0.85f),
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(6.dp)
                                ) {
                                    Text(
                                        text = "Unavailable",
                                        color = SecondaryText,
                                        fontSize = 10.sp,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = programme.title,
                            color = PrimaryText,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${programme.genre} · ${programme.totalEpisodes} eps",
                            color = SecondaryText,
                            fontSize = 12.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BrandConfig
import com.example.ui.theme.AccentLime
import com.example.ui.theme.BorderColor
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.PrimaryText
import com.example.ui.theme.RaisedSurface
import com.example.ui.theme.SecondaryText
import java.util.Locale

fun artworkResFor(key: String): Int = when (key) {
    "img_after_the_rain" -> R.drawable.img_after_the_rain
    "img_the_harbour" -> R.drawable.img_the_harbour
    "img_flatmates" -> R.drawable.img_flatmates
    "img_manchester_viaduct" -> R.drawable.img_manchester_viaduct
    else -> R.drawable.img_after_the_rain
}

fun formatDurationSeconds(seconds: Double): String {
    val total = seconds.toLong().coerceAtLeast(0L)
    val mins = total / 60L
    val secs = total % 60L
    return String.format(Locale.UK, "%02d:%02d", mins, secs)
}

@Composable
fun BrandWordmark(
    config: BrandConfig,
    modifier: Modifier = Modifier
) {
    val word = buildAnnotatedString {
        withStyle(
            SpanStyle(
                color = PrimaryText,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 27.sp
            )
        ) {
            append(config.wordmarkPrefix.lowercase())
        }
        withStyle(
            SpanStyle(
                color = AccentLime,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                fontSize = 30.sp
            )
        ) {
            append(config.wordmarkSuffix.uppercase())
        }
    }
    Text(
        text = word,
        modifier = modifier.semantics {
            contentDescription = "${config.wordmarkPrefix}${config.wordmarkSuffix} home"
        }
    )
}

data class NavTabSpec(
    val routeKey: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

val PrimaryNavTabs = listOf(
    NavTabSpec("home", "Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    NavTabSpec("search", "Search", Icons.Filled.Search, Icons.Filled.Search, "nav_search"),
    NavTabSpec("live", "Live", Icons.Filled.Sensors, Icons.Filled.Sensors, "nav_live"),
    NavTabSpec("mylist", "My list", Icons.Filled.Add, Icons.Filled.Add, "nav_mylist")
)

@Composable
fun VistaXBottomBar(
    currentTab: String,
    onTabSelected: (String) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = DarkBackground,
        tonalElevation = 0.dp
    ) {
        Column {
            HorizontalDivider(thickness = 0.5.dp, color = BorderColor)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimaryNavTabs.forEach { tab ->
                    val selected = currentTab == tab.routeKey
                    val tint = if (selected) AccentLime else SecondaryText
                    Column(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onTabSelected(tab.routeKey) }
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(23.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = tint,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VistaXNavigationRail(
    currentTab: String,
    brandConfig: BrandConfig,
    onTabSelected: (String) -> Unit
) {
    NavigationRail(
        containerColor = DarkSurface,
        contentColor = PrimaryText,
        modifier = Modifier.fillMaxHeight()
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        BrandWordmark(config = brandConfig, modifier = Modifier.padding(horizontal = 12.dp))
        Spacer(modifier = Modifier.height(20.dp))
        PrimaryNavTabs.forEach { tab ->
            val selected = currentTab == tab.routeKey
            NavigationRailItem(
                selected = selected,
                onClick = { onTabSelected(tab.routeKey) },
                icon = {
                    Icon(
                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.label
                    )
                },
                label = { Text(tab.label, fontSize = 11.sp) },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = DarkBackground,
                    selectedTextColor = AccentLime,
                    indicatorColor = AccentLime,
                    unselectedIconColor = SecondaryText,
                    unselectedTextColor = SecondaryText
                ),
                modifier = Modifier.testTag(tab.testTag)
            )
        }
    }
}

@Composable
fun ConceptNoticeFooter(
    notice: String,
    isBackendOnline: Boolean,
    pendingQueueCount: Int,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = notice,
            color = SecondaryText.copy(alpha = 0.8f),
            fontSize = 11.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        val modeText = if (isBackendOnline) {
            "Connected to FastAPI backend"
        } else {
            "Standalone demo mode · Offline Room cache"
        }
        val queueSuffix = if (pendingQueueCount > 0) " · $pendingQueueCount queued" else ""
        Text(
            text = modeText + queueSuffix,
            color = SecondaryText.copy(alpha = 0.65f),
            fontSize = 10.sp
        )
    }
}

@Composable
fun ProfileAvatarChip(
    name: String,
    isKids: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(38.dp)
            .clip(CircleShape)
            .background(RaisedSurface)
            .border(1.dp, if (isKids) AccentLime else BorderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = name.take(1).uppercase(),
            color = AccentLime,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
    }
}

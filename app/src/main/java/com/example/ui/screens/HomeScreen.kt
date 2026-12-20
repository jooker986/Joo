package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.tr
import com.example.data.model.ChannelItem
import com.example.data.model.HeroBannerItem
import com.example.data.model.MediaItem
import com.example.ui.components.ChannelCardItem
import com.example.ui.components.HeroSlider
import com.example.ui.components.MediaCardItem
import com.example.ui.components.SaribBottomNav
import com.example.ui.components.SaribTopHeader
import com.example.ui.theme.SaribCardBg
import com.example.ui.theme.SaribCardBorderSubtle
import com.example.ui.theme.SaribCyanAccent
import com.example.ui.theme.SaribElectricBlue
import com.example.ui.theme.SaribTextPrimary
import com.example.ui.theme.SaribTextSecondary

@Composable
fun HomeScreen(
    heroSliders: List<HeroBannerItem>,
    popularChannels: List<ChannelItem>,
    movies: List<MediaItem> = emptyList(),
    series: List<MediaItem> = emptyList(),
    selectedChip: String,
    onChipSelected: (String) -> Unit,
    onMenuClick: () -> Unit,
    onTelegramClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onSearchClick: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onChannelClick: (ChannelItem) -> Unit,
    onMediaClick: (MediaItem) -> Unit = {},
    onHeroWatchClick: (HeroBannerItem) -> Unit,
    onViewAllChannelsClick: () -> Unit,
    onViewAllEntertainmentClick: () -> Unit = {},
    currentTab: String,
    onTabSelected: (String) -> Unit,
    onFavoriteToggle: (ChannelItem) -> Unit = {},
    onMediaFavoriteToggle: ((MediaItem) -> Unit)? = null,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    showBars: Boolean = true,
    modifier: Modifier = Modifier
) {
    val content: @Composable (Modifier) -> Unit = { paddingModifier ->
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .then(paddingModifier)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = if (showBars) 88.dp else 80.dp)
        ) {
            // Notice / Marquee Strip (like XTV "الحمدلله")
            item {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SaribCardBg)
                        .border(1.dp, SaribCardBorderSubtle, RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "مرحباً بك في TOTTI TV • بث مباشر وأفلام ومسلسلات",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color(0xFFFBBF24),
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // 4 Square Shortcut Cards (القنوات, الأفلام, المسلسلات, كرة القدم)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    XtvHomeShortcutCard(
                        title = "القنوات",
                        icon = Icons.Default.LiveTv,
                        onClick = { onCategoryClick("channels") },
                        modifier = Modifier.weight(1f)
                    )
                    XtvHomeShortcutCard(
                        title = "الأفلام",
                        icon = Icons.Default.Movie,
                        onClick = { onCategoryClick("movies") },
                        modifier = Modifier.weight(1f)
                    )
                    XtvHomeShortcutCard(
                        title = "المسلسلات",
                        icon = Icons.Default.VideoLibrary,
                        onClick = { onCategoryClick("series") },
                        modifier = Modifier.weight(1f)
                    )
                    XtvHomeShortcutCard(
                        title = "كرة القدم",
                        icon = Icons.Default.SportsSoccer,
                        onClick = { onCategoryClick("matches") },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            // Featured Movies (تابع المشاهدة / أحدث الأفلام)
            if (movies.isNotEmpty()) {
                item {
                    XtvSectionHeader(
                        title = "أحدث الأفلام",
                        badgeText = null,
                        onViewAllClick = onViewAllEntertainmentClick
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(movies.take(10), key = { it.id }, contentType = { "home_movie" }) { movie ->
                            MediaCardItem(
                                item = movie,
                                onClick = onMediaClick,
                                onFavoriteToggle = onMediaFavoriteToggle
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                }
            }

            // Featured Series (أحدث المسلسلات)
            if (series.isNotEmpty()) {
                item {
                    XtvSectionHeader(
                        title = "أحدث المسلسلات",
                        badgeText = null,
                        onViewAllClick = onViewAllEntertainmentClick
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(series.take(10), key = { it.id }, contentType = { "home_series" }) { s ->
                            MediaCardItem(
                                item = s,
                                onClick = onMediaClick,
                                onFavoriteToggle = onMediaFavoriteToggle
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                }
            }

            // Hero Slider
            if (heroSliders.isNotEmpty()) {
                item {
                    HeroSlider(
                        sliders = heroSliders,
                        onWatchClick = onHeroWatchClick
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                }
            }

            // Most Watched Channels (تصنيفات القنوات / الأكثر مشاهدة)
            item {
                XtvSectionHeader(
                    title = tr("most_watched"),
                    badgeText = "عرض الكل",
                    onViewAllClick = onViewAllChannelsClick
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(popularChannels, key = { it.id }, contentType = { "popular_channel" }) { channel ->
                        ChannelCardItem(
                            channel = channel,
                            onClick = onChannelClick,
                            onFavoriteToggle = onFavoriteToggle
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showBars) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                SaribTopHeader(
                    onMenuClick = onMenuClick,
                    onTelegramClick = onTelegramClick,
                    onFavoritesClick = onFavoritesClick,
                    onSearchClick = onSearchClick
                )
            },
            bottomBar = {
                SaribBottomNav(
                    currentTab = currentTab,
                    onTabSelected = onTabSelected
                )
            }
        ) { innerPadding ->
            content(Modifier.padding(innerPadding))
        }
    } else {
        content(Modifier)
    }
}

@Composable
private fun XtvHomeShortcutCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, SaribCardBorderSubtle, RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = SaribCardBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SaribElectricBlue),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = SaribTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun XtvSectionHeader(
    title: String,
    badgeText: String?,
    onViewAllClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(SaribCyanAccent)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = SaribTextPrimary,
                    fontSize = 18.sp
                )
            )
        }

        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(SaribCardBg)
                    .border(1.dp, SaribCardBorderSubtle, RoundedCornerShape(16.dp))
                    .clickable { onViewAllClick() }
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = SaribCyanAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }
    }
}

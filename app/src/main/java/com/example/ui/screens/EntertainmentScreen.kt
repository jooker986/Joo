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
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.WatchHistoryEntity
import com.example.data.model.ChannelCategory
import com.example.data.model.MediaItem
import com.example.ui.components.LargeChannelCategoryCard
import com.example.ui.components.SaribBottomNav
import com.example.ui.components.SaribTopHeader
import com.example.ui.theme.SaribCardBg
import com.example.ui.theme.SaribCardBorderSubtle
import com.example.ui.theme.SaribCyanAccent
import com.example.ui.theme.SaribElectricBlue
import com.example.ui.theme.SaribTextMuted
import com.example.ui.theme.SaribTextPrimary
import com.example.ui.theme.SaribTextSecondary

@Composable
fun EntertainmentScreen(
    movies: List<MediaItem>,
    series: List<MediaItem>,
    anime: List<MediaItem>,
    entertainmentCategories: List<ChannelCategory>,
    vodCategories: List<ChannelCategory>,
    seriesCategories: List<ChannelCategory>,
    watchHistory: List<WatchHistoryEntity> = emptyList(),
    onCategoryClick: (ChannelCategory) -> Unit,
    onMediaClick: (MediaItem) -> Unit,
    onWatchHistoryClick: (WatchHistoryEntity) -> Unit = {},
    onDeleteWatchHistoryItem: (String) -> Unit = {},
    onClearWatchHistory: () -> Unit = {},
    onFavoriteToggle: ((MediaItem) -> Unit)? = null,
    onMenuClick: () -> Unit,
    onTelegramClick: () -> Unit,
    onFavoritesClick: () -> Unit,
    onSearchClick: () -> Unit,
    currentTab: String,
    onTabSelected: (String) -> Unit,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
    showBars: Boolean = true,
    modifier: Modifier = Modifier
) {
    var selectedFilterIndex by rememberSaveable { mutableStateOf(0) }
    val filterTabs = listOf("الكل", "الأفلام", "المسلسلات", "الأنمي", "الأقسام")

    val displayedItems = remember(selectedFilterIndex, movies, series, anime) {
        when (selectedFilterIndex) {
            1 -> movies
            2 -> series
            3 -> anime
            else -> (movies + series + anime)
        }
    }

    val headerTitle = when (selectedFilterIndex) {
        1 -> "الأفلام"
        2 -> "المسلسلات"
        3 -> "الأنمي"
        4 -> "التصنيفات"
        else -> "الكل"
    }

    val countBadge = when (selectedFilterIndex) {
        1 -> "${movies.size} فيلم"
        2 -> "${series.size} مسلسل"
        3 -> "${anime.size} أنمي"
        4 -> "${entertainmentCategories.size} قسم"
        else -> "${displayedItems.size} عمل"
    }

    val content: @Composable (Modifier) -> Unit = { paddingModifier ->
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .then(paddingModifier)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(bottom = if (showBars) 88.dp else 80.dp)
        ) {
            // Header Title + Count Badge (like XTV "المسلسلات | 4599 مسلسل")
            item {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height(24.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(SaribCyanAccent)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = SaribTextPrimary
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(SaribCardBg)
                            .border(1.dp, SaribCardBorderSubtle, RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = countBadge,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = SaribTextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Pill Category Filter Row
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filterTabs.size) { index ->
                        val isSelected = selectedFilterIndex == index
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (isSelected) SaribElectricBlue else SaribCardBg)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) Color.Transparent else SaribCardBorderSubtle,
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clickable { selectedFilterIndex = index }
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = filterTabs[index],
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) Color.White else SaribTextPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // 3-Column Poster Grid OR Categories List
            if (selectedFilterIndex == 4) {
                items(entertainmentCategories, key = { it.id }) { cat ->
                    Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                        LargeChannelCategoryCard(
                            category = cat,
                            onClick = { onCategoryClick(cat) }
                        )
                    }
                }
            } else if (displayedItems.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "جاري تحميل المحتوى من السيرفر...",
                            style = MaterialTheme.typography.bodyMedium.copy(color = SaribTextMuted)
                        )
                    }
                }
            } else {
                val chunked = displayedItems.chunked(3)
                items(chunked.size) { rowIndex ->
                    val rowItems = chunked[rowIndex]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { media ->
                            XtvPosterGridCard(
                                item = media,
                                onClick = { onMediaClick(media) },
                                onFavoriteToggle = onFavoriteToggle,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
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
private fun XtvPosterGridCard(
    item: MediaItem,
    onClick: () -> Unit,
    onFavoriteToggle: ((MediaItem) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val imageUrl = item.posterUrl.ifBlank { item.backdropUrl }

    Card(
        modifier = modifier
            .aspectRatio(0.68f)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, SaribCardBorderSubtle, RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SaribCardBg)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (imageUrl.isNotBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF7F1D1D), Color(0xFF14141B))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Movie,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            // Bottom dark gradient for text readability
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                Color(0x33000000),
                                Color(0xEE0A0A0D)
                            )
                        )
                    )
            )

            // Favorite Star Button (Top Right)
            if (onFavoriteToggle != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0x88000000))
                        .clickable { onFavoriteToggle(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "المفضلة",
                        tint = if (item.isFavorite) Color(0xFFFBBF24) else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Bottom Genre + Title
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                if (item.genre.isNotBlank()) {
                    Text(
                        text = item.genre,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = SaribCyanAccent,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

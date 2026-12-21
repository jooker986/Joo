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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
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
import com.example.data.model.ContentType
import com.example.data.model.MediaItem
import com.example.ui.components.LargeChannelCategoryCard
import com.example.ui.components.SaribBottomNav
import com.example.ui.components.SaribTopHeader
import com.example.ui.theme.SaribCardBg
import com.example.ui.theme.SaribCardBorderSubtle
import com.example.ui.theme.SaribCyanAccent
import com.example.ui.theme.SaribElectricBlue
import com.example.ui.theme.SaribGoldRating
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
            contentPadding = PaddingValues(bottom = if (showBars) 92.dp else 80.dp)
        ) {
            // Header Title + Count Badge
            item {
                Spacer(modifier = Modifier.height(12.dp))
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
                                .height(26.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(SaribCyanAccent)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                color = SaribTextPrimary
                            )
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(SaribCardBg)
                            .border(1.dp, SaribCyanAccent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = countBadge,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = SaribTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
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
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    if (isSelected) {
                                        Brush.horizontalGradient(
                                            listOf(SaribElectricBlue, Color(0xFFB91C1C))
                                        )
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(SaribCardBg, SaribCardBg)
                                        )
                                    }
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) Color.Transparent else SaribCardBorderSubtle,
                                    shape = RoundedCornerShape(22.dp)
                                )
                                .clickable { selectedFilterIndex = index }
                                .padding(horizontal = 18.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = filterTabs[index],
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) Color.White else SaribTextSecondary,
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
                            .padding(vertical = 48.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Default.Movie,
                                contentDescription = null,
                                tint = SaribCyanAccent.copy(alpha = 0.6f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "جاري تحميل المحتوى من السيرفر...",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = SaribTextMuted,
                                    fontWeight = FontWeight.Medium
                                )
                            )
                        }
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
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        rowItems.forEach { media ->
                            TottiPosterGridCard(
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
private fun TottiPosterGridCard(
    item: MediaItem,
    onClick: () -> Unit,
    onFavoriteToggle: ((MediaItem) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val imageUrl = item.posterUrl.ifBlank { item.backdropUrl }
    val typeLabel = when (item.type) {
        ContentType.SERIES -> "مسلسل"
        ContentType.ANIME -> "أنمي"
        else -> "فيلم"
    }
    val hasRating = item.rating.isNotBlank() && item.rating != "0" && item.rating != "0.0"

    Card(
        modifier = modifier
            .aspectRatio(0.66f)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, SaribCardBorderSubtle, RoundedCornerShape(14.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SaribCardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 1. Full Poster Image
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
                                listOf(Color(0xFF7F1D1D), Color(0xFF1A1A24), Color(0xFF0A0A0D))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.type == ContentType.SERIES) Icons.Default.Tv else Icons.Default.Movie,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.65f),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            // 2. Smooth Dark Gradient Overlay (Top subtle + Bottom strong)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0.0f to Color(0x55000000),
                                0.25f to Color.Transparent,
                                0.55f to Color(0x33000000),
                                0.80f to Color(0xCC0A0A0D),
                                1.0f to Color(0xFA0A0A0D)
                            )
                        )
                    )
            )

            // 3. Top Start: Rating Badge
            if (hasRating) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xCC0E0E13))
                        .border(0.5.dp, SaribGoldRating.copy(alpha = 0.5f), RoundedCornerShape(7.dp))
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = SaribGoldRating,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = item.rating.take(3),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            )
                        )
                    }
                }
            }

            // 4. Top End: Favorite Star Button
            if (onFavoriteToggle != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(Color(0xAA0E0E13))
                        .clickable { onFavoriteToggle(item) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "المفضلة",
                        tint = if (item.isFavorite) SaribGoldRating else Color.White,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // 5. Bottom Metadata: Type + Year + Genre + Title
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(SaribElectricBlue.copy(alpha = 0.9f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = typeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    if (item.year.isNotBlank()) {
                        Text(
                            text = item.year,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        lineHeight = 14.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.duration.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            tint = SaribCyanAccent,
                            modifier = Modifier.size(10.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = item.duration,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = SaribTextSecondary,
                                fontSize = 8.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

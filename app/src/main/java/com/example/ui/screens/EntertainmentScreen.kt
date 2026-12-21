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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

@OptIn(ExperimentalMaterial3Api::class)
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
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf("all") }
    var showCategoriesSheet by remember { mutableStateOf(false) }
    var categorySearchQuery by remember { mutableStateOf("") }

    val filterTabs = listOf("الكل", "الأفلام", "المسلسلات", "الأنمي", "الأقسام")

    // التصنيفات المتاحة حسب التبويب المختار
    val activeCategories = remember(selectedFilterIndex, vodCategories, seriesCategories, entertainmentCategories) {
        when (selectedFilterIndex) {
            1 -> vodCategories
            2 -> seriesCategories
            else -> (vodCategories + seriesCategories + entertainmentCategories).distinctBy { it.id }
        }
    }

    // فلترة العناصر حسب التبويب + التصنيف + البحث الفوري
    val displayedItems = remember(selectedFilterIndex, selectedCategoryId, searchQuery, movies, series, anime) {
        val baseList = when (selectedFilterIndex) {
            1 -> movies
            2 -> series
            3 -> anime
            else -> (movies + series + anime)
        }

        val byCategory = if (selectedCategoryId == "all" || selectedCategoryId.isBlank()) {
            baseList
        } else {
            val cleanId = selectedCategoryId.removePrefix("vod_").removePrefix("series_")
            baseList.filter {
                it.genre.equals(selectedCategoryId, ignoreCase = true) ||
                    it.genre.equals(cleanId, ignoreCase = true) ||
                    it.genre.contains(cleanId, ignoreCase = true)
            }
        }

        if (searchQuery.isBlank()) {
            byCategory
        } else {
            val q = searchQuery.trim()
            byCategory.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.genre.contains(q, ignoreCase = true) ||
                    it.year.contains(q, ignoreCase = true)
            }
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
        1 -> "${displayedItems.size} فيلم"
        2 -> "${displayedItems.size} مسلسل"
        3 -> "${displayedItems.size} أنمي"
        4 -> "${activeCategories.size} قسم"
        else -> "${displayedItems.size} عمل"
    }

    // نافذة عرض كل التصنيفات للوصول السريع والبحث فيها
    if (showCategoriesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val filteredCats = remember(categorySearchQuery, activeCategories) {
            if (categorySearchQuery.isBlank()) activeCategories
            else activeCategories.filter { it.name.contains(categorySearchQuery.trim(), ignoreCase = true) }
        }

        ModalBottomSheet(
            onDismissRequest = { showCategoriesSheet = false },
            sheetState = sheetState,
            containerColor = Color(0xFF14141B),
            contentColor = SaribTextPrimary
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "كل التصنيفات (${activeCategories.size})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                    IconButton(onClick = { showCategoriesSheet = false }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "إغلاق",
                            tint = SaribTextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // بحث جوه التصنيفات
                InlineSearchBar(
                    query = categorySearchQuery,
                    onQueryChange = { categorySearchQuery = it },
                    placeholder = "ابحث عن تصنيف..."
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        val isAll = selectedCategoryId == "all"
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isAll) SaribElectricBlue else SaribCardBg)
                                .border(
                                    1.dp,
                                    if (isAll) Color.Transparent else SaribCardBorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    selectedCategoryId = "all"
                                    showCategoriesSheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "الكل",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    items(filteredCats, key = { it.id }) { cat ->
                        val isSelected = selectedCategoryId == cat.id
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) SaribElectricBlue else SaribCardBg)
                                .border(
                                    1.dp,
                                    if (isSelected) Color.Transparent else SaribCardBorderSubtle,
                                    RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    selectedCategoryId = cat.id
                                    showCategoriesSheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) Color.White else SaribTextPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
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
            // 1. Header Title + Count Badge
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
                Spacer(modifier = Modifier.height(10.dp))
            }

            // 2. شريط البحث الفوري المدمج
            if (selectedFilterIndex != 4) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 14.dp)) {
                        InlineSearchBar(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            placeholder = "ابحث بالاسم أو السنة أو التصنيف..."
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // 3. شريط التبويبات الرئيسية (الكل / الأفلام / المسلسلات / الأنمي / الأقسام)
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
                                .clickable {
                                    selectedFilterIndex = index
                                    selectedCategoryId = "all"
                                }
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
                Spacer(modifier = Modifier.height(10.dp))
            }

            // 4. شريط التصنيفات السريع مع زرار فتح كل التصنيفات
            if (selectedFilterIndex != 4 && activeCategories.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // زرار فتح شبكة كل التصنيفات
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(SaribCardBg)
                                .border(1.dp, SaribCyanAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .clickable { showCategoriesSheet = true }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.GridView,
                                    contentDescription = "كل التصنيفات",
                                    tint = SaribCyanAccent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "التصنيفات",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(end = 10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            item {
                                val isAll = selectedCategoryId == "all"
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (isAll) SaribElectricBlue else SaribCardBg)
                                        .border(
                                            1.dp,
                                            if (isAll) Color.Transparent else SaribCardBorderSubtle,
                                            RoundedCornerShape(18.dp)
                                        )
                                        .clickable { selectedCategoryId = "all" }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "الكل",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (isAll) Color.White else SaribTextSecondary,
                                            fontWeight = if (isAll) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                }
                            }

                            items(activeCategories, key = { it.id }) { cat ->
                                val isSelected = selectedCategoryId == cat.id
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(if (isSelected) SaribElectricBlue else SaribCardBg)
                                        .border(
                                            1.dp,
                                            if (isSelected) Color.Transparent else SaribCardBorderSubtle,
                                            RoundedCornerShape(18.dp)
                                        )
                                        .clickable { selectedCategoryId = cat.id }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = if (isSelected) Color.White else SaribTextSecondary,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
            }

            // 5. 3-Column Poster Grid OR Categories List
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
                                imageVector = if (searchQuery.isNotBlank()) Icons.Default.Search else Icons.Default.Movie,
                                contentDescription = null,
                                tint = SaribCyanAccent.copy(alpha = 0.6f),
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = if (searchQuery.isNotBlank()) "لا توجد نتائج مطابقة للبحث" else "جاري تحميل المحتوى من السيرفر...",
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
private fun InlineSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SaribCardBg)
            .border(1.dp, if (query.isNotBlank()) SaribCyanAccent else SaribCardBorderSubtle, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = if (query.isNotBlank()) SaribCyanAccent else SaribTextMuted,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart
        ) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = SaribTextMuted,
                        fontSize = 13.sp
                    )
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                cursorBrush = SolidColor(SaribCyanAccent),
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "مسح البحث",
                    tint = SaribTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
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

package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.CategoryEntity
import com.example.data.local.ChannelEntity
import com.example.data.local.FavoriteEntity
import com.example.data.local.MatchEntity
import com.example.data.local.MediaEntity
import com.example.data.local.SaribDatabase
import com.example.data.model.ChannelCategory
import com.example.data.model.ChannelItem
import com.example.data.model.ContentType
import com.example.data.model.HeroBannerItem
import com.example.data.model.MatchItem
import com.example.data.model.MatchStreamOverride
import com.example.data.model.MediaItem
import com.example.data.model.NewsArticle
import com.example.data.remote.FirebaseStreamManager
import com.example.data.remote.MatchesApiClient
import com.example.data.remote.RemoteStreamConfig
import com.example.data.remote.XtreamApiClient
import com.example.util.SecurityChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class SaribRepository(private val context: Context) {

    private val db = SaribDatabase.getDatabase(context)
    private val dao = db.saribDao()

    private val firebaseStreamManager = FirebaseStreamManager(context)
    private var currentRemoteConfig = RemoteStreamConfig()

    private val xtreamClient = XtreamApiClient(
        serverHost = currentRemoteConfig.serverHost,
        username = currentRemoteConfig.username,
        password = currentRemoteConfig.password
    )
    private val seriesXtreamClient = XtreamApiClient(
        serverHost = currentRemoteConfig.seriesAccount.serverHost,
        username = currentRemoteConfig.seriesAccount.username,
        password = currentRemoteConfig.seriesAccount.password
    )
    private val vodXtreamClient = XtreamApiClient(
        serverHost = currentRemoteConfig.vodAccount.serverHost,
        username = currentRemoteConfig.vodAccount.username,
        password = currentRemoteConfig.vodAccount.password
    )
    private val liveXtreamClient = XtreamApiClient(
        serverHost = currentRemoteConfig.liveXtreamAccount.serverHost,
        username = currentRemoteConfig.liveXtreamAccount.username,
        password = currentRemoteConfig.liveXtreamAccount.password
    )
    private val categorySeriesClients = mutableMapOf<String, XtreamApiClient>()
    private val categoryVodClients = mutableMapOf<String, XtreamApiClient>()

    private val matchesClient = MatchesApiClient(
        apiUrlBase = currentRemoteConfig.matchesApiUrl
    )

    private val _heroSliders = MutableStateFlow<List<HeroBannerItem>>(emptyList())
    val heroSliders: StateFlow<List<HeroBannerItem>> = _heroSliders.asStateFlow()

    private val _newsList = MutableStateFlow<List<NewsArticle>>(emptyList())
    val newsList: StateFlow<List<NewsArticle>> = _newsList.asStateFlow()

    fun getSeriesClientForCategory(categoryId: String?): XtreamApiClient {
        if (!categoryId.isNullOrBlank()) {
            val cleanCatId = categoryId.removePrefix("xt_ser_cat_").removePrefix("series_")
            categorySeriesClients[cleanCatId]?.let { return it }
            categorySeriesClients[categoryId]?.let { return it }
            val account = currentRemoteConfig.seriesCategoriesAccounts[cleanCatId] ?: currentRemoteConfig.seriesCategoriesAccounts[categoryId]
            if (account != null) {
                val client = XtreamApiClient(account.serverHost, account.username, account.password)
                categorySeriesClients[cleanCatId] = client
                return client
            }
        }
        return seriesXtreamClient
    }

    fun getVodClientForCategory(categoryId: String?): XtreamApiClient {
        if (!categoryId.isNullOrBlank()) {
            val cleanCatId = categoryId.removePrefix("xt_vod_cat_").removePrefix("vod_").removePrefix("movies_")
            categoryVodClients[cleanCatId]?.let { return it }
            categoryVodClients[categoryId]?.let { return it }
            val account = currentRemoteConfig.vodCategoriesAccounts[cleanCatId] ?: currentRemoteConfig.vodCategoriesAccounts[categoryId]
            if (account != null) {
                val client = XtreamApiClient(account.serverHost, account.username, account.password)
                categoryVodClients[cleanCatId] = client
                return client
            }
        }
        return vodXtreamClient
    }

    suspend fun initializeBackendConnection(): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            loadBundledAssets()

            val securityStatus = SecurityChecker.performSecurityAudit(context)
            if (!securityStatus.isSecure) {
                Log.w("SaribRepository", "Security issue detected: ${securityStatus.message}")
                return@withContext Result.failure(Exception(securityStatus.message))
            }

            try {
                val firebaseConfig = firebaseStreamManager.fetchRemoteConfig()
                currentRemoteConfig = firebaseConfig
                xtreamClient.updateCredentials(
                    host = firebaseConfig.serverHost,
                    user = firebaseConfig.username,
                    pass = firebaseConfig.password
                )
                seriesXtreamClient.updateCredentials(
                    host = firebaseConfig.seriesAccount.serverHost,
                    user = firebaseConfig.seriesAccount.username,
                    pass = firebaseConfig.seriesAccount.password
                )
                vodXtreamClient.updateCredentials(
                    host = firebaseConfig.vodAccount.serverHost,
                    user = firebaseConfig.vodAccount.username,
                    pass = firebaseConfig.vodAccount.password
                )
                liveXtreamClient.updateCredentials(
                    host = firebaseConfig.liveXtreamAccount.serverHost,
                    user = firebaseConfig.liveXtreamAccount.username,
                    pass = firebaseConfig.liveXtreamAccount.password
                )
                categorySeriesClients.clear()
                firebaseConfig.seriesCategoriesAccounts.forEach { (catId, acc) ->
                    categorySeriesClients[catId] = XtreamApiClient(acc.serverHost, acc.username, acc.password)
                }
                categoryVodClients.clear()
                firebaseConfig.vodCategoriesAccounts.forEach { (catId, acc) ->
                    categoryVodClients[catId] = XtreamApiClient(acc.serverHost, acc.username, acc.password)
                }

                matchesClient.apiUrlBase = firebaseConfig.matchesApiUrl
                if (firebaseConfig.apiFootballKey.isNotBlank()) {
                    matchesClient.apiFootballKey = firebaseConfig.apiFootballKey
                }
                val dedicatedApiKey = firebaseStreamManager.fetchMatchesApiKey()
                if (!dedicatedApiKey.isNullOrBlank()) {
                    matchesClient.apiFootballKey = dedicatedApiKey
                }
            } catch (e: Exception) {
                Log.w("SaribRepository", "Could not load Firebase config: ${e.message}")
            }

            try {
                kotlinx.coroutines.withTimeoutOrNull(1000L) {
                    val remoteSliders = firebaseStreamManager.fetchSliders()
                    if (remoteSliders.isNotEmpty()) {
                        _heroSliders.value = remoteSliders
                    }
                }
            } catch (e: Exception) {
                Log.w("SaribRepository", "Could not load Firebase sliders: ${e.message}")
            }

            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                try {
                    fetchMatchesForDay(0)
                    fetchMatchesForDay(-1)
                    fetchMatchesForDay(1)
                } catch (e: Exception) {
                    Log.w("SaribRepository", "Preload matches note: ${e.message}")
                }
                syncAllContentInBackground(force = false)
            }

            Result.success(true)
        } catch (e: Exception) {
            Log.e("SaribRepository", "Backend initialization error: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun syncAllContentInBackground(force: Boolean = false) = withContext(Dispatchers.IO) {
        try {
            Log.d("SaribRepository", "Starting background progressive categories & content sync...")
            coroutineScope {
                // 1. Live & M3U Channel Categories
                launch {
                    try {
                        val customCats = firebaseStreamManager.fetchCustomCategories()
                        if (customCats.isNotEmpty()) {
                            dao.insertCategories(customCats.map { it.toEntity() })
                        }
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "Custom categories sync error: ${e.message}")
                    }

                    try {
                        if (currentRemoteConfig.isLiveXtreamEnabled && currentRemoteConfig.liveXtreamAccount.serverHost.isNotBlank()) {
                            liveXtreamClient.fetchLiveCategories(batchSize = 50) { bCats ->
                                if (bCats.isNotEmpty()) {
                                    dao.insertCategories(bCats.map { it.toEntity() })
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "Live Xtream progressive sync error: ${e.message}")
                    }

                    try {
                        val m3uSources = firebaseStreamManager.fetchM3uSources()
                        val sourcesToFetch = mutableListOf<Pair<String, String>>()
                        if (currentRemoteConfig.m3uPlaylistUrl.isNotBlank()) {
                            sourcesToFetch.add(Pair(currentRemoteConfig.m3uPlaylistUrl, "باقة القنوات المباشرة"))
                        }
                        for (src in m3uSources) {
                            if (src.url.isNotBlank() && src.isEnabled) {
                                sourcesToFetch.add(Pair(src.url, src.name.ifBlank { "باقة M3U سحابية" }))
                            }
                        }
                        try {
                            val userM3uList = com.example.data.local.AppPreferences(context).getCustomM3uList()
                            for (userSrc in userM3uList) {
                                if (userSrc.first.isNotBlank()) {
                                    sourcesToFetch.add(Pair(userSrc.first, userSrc.second))
                                }
                            }
                        } catch (e: Exception) {
                            Log.w("SaribRepository", "Error reading custom M3U preferences: ${e.message}")
                        }

                        for ((url, name) in sourcesToFetch.distinctBy { it.first }) {
                            try {
                                com.example.util.M3uPlaylistParser.parseFromUrlStreaming(
                                    playlistUrl = url,
                                    defaultGroupName = name,
                                    batchSize = 100
                                ) { bCats, bChs, bMCats, bMovs ->
                                    if (bCats.isNotEmpty()) dao.insertCategories(bCats.map { it.toEntity() })
                                    if (bChs.isNotEmpty()) dao.insertChannels(bChs.map { it.toEntity() })
                                    if (bMCats.isNotEmpty()) dao.insertCategories(bMCats.map { it.toEntity() })
                                    if (bMovs.isNotEmpty()) dao.insertMediaItems(bMovs.map { it.toEntity() })
                                }
                            } catch (e: Exception) {
                                Log.w("SaribRepository", "Error progressive streaming M3U $url: ${e.message}")
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "M3U category streaming sync error: ${e.message}")
                    }
                }

                // 2. VOD & Series from Xtream Server (85.137.57.242)
                launch {
                    try {
                        vodXtreamClient.fetchVodCategories(batchSize = 50) { bCats ->
                            if (bCats.isNotEmpty()) {
                                dao.insertCategories(bCats.map { it.toEntity() })
                            }
                        }
                        vodXtreamClient.fetchVodStreams(categoryId = null, batchSize = 50) { bMovies ->
                            if (bMovies.isNotEmpty()) {
                                dao.insertMediaItems(bMovies.map { it.toEntity() })
                            }
                        }
                        seriesXtreamClient.fetchSeriesCategories(batchSize = 50) { bCats ->
                            if (bCats.isNotEmpty()) {
                                dao.insertCategories(bCats.map { it.toEntity() })
                            }
                        }
                        seriesXtreamClient.fetchSeries(categoryId = null, batchSize = 50) { bSeries ->
                            if (bSeries.isNotEmpty()) {
                                dao.insertMediaItems(bSeries.map { it.toEntity() })
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "VOD/Series Xtream sync error: ${e.message}")
                    }
                }

                // 3. Matches & Top Content
                launch {
                    try {
                        val remoteMatches = fetchMatchesForDay(0)
                        if (remoteMatches.isNotEmpty()) {
                            dao.insertMatches(remoteMatches.map { it.toEntity() })
                        }
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "Matches sync error: ${e.message}")
                    }
                    try {
                        val customChannels = firebaseStreamManager.fetchCustomChannels()
                        if (customChannels.isNotEmpty()) {
                            dao.insertChannels(customChannels.map { it.toEntity() })
                        }
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "Custom channels sync error: ${e.message}")
                    }
                }

                // 4. News
                launch {
                    try {
                        fetchNews()
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "News sync error: ${e.message}")
                    }
                }
            }
            Log.d("SaribRepository", "Background progressive sync finished successfully.")
        } catch (e: Exception) {
            Log.w("SaribRepository", "Background sync encountered error: ${e.message}")
        }
    }

    suspend fun clearCache() = withContext(Dispatchers.IO) {
        dao.clearAllChannels()
        dao.clearAllCategories()
        dao.clearAllMedia()
        dao.clearAllMatches()
    }

    suspend fun getChannelsForCategoryOnDemand(
        categoryId: String,
        categoryName: String = "",
        forceRefresh: Boolean = false,
        onBatchLoaded: suspend (List<ChannelItem>) -> Unit = {}
    ): List<ChannelItem> = withContext(Dispatchers.IO) {
        try {
            if (forceRefresh) {
                val freshFirebaseChannels = firebaseStreamManager.fetchCustomChannels()
                if (freshFirebaseChannels.isNotEmpty()) {
                    dao.insertChannels(freshFirebaseChannels.map { it.toEntity() })
                }
            }

            if (categoryId.isBlank() || categoryId == "all" || categoryId == "custom") {
                val all = dao.getAllChannelsList().map { it.toModel() }
                if (all.isNotEmpty()) onBatchLoaded(all)
                return@withContext all
            }

            val categoryChannels = dao.getChannelsListByCategory(categoryId)
            if (categoryChannels.isNotEmpty() && !forceRefresh) {
                val mapped = categoryChannels.map { it.toModel() }
                onBatchLoaded(mapped)
                return@withContext mapped
            }

            val isXtreamCategory = !categoryId.startsWith("m3u_") && !categoryId.startsWith("fb_") && !categoryId.startsWith("api_")
            if (isXtreamCategory && currentRemoteConfig.isLiveXtreamEnabled && currentRemoteConfig.liveXtreamAccount.serverHost.isNotBlank()) {
                try {
                    val cleanLiveCatId = categoryId.removePrefix("live_")
                    val remoteChannels = liveXtreamClient.fetchLiveStreams(
                        categoryId = cleanLiveCatId,
                        batchSize = 20
                    ) { batch ->
                        if (batch.isNotEmpty()) {
                            dao.insertChannels(batch.map { it.toEntity() })
                            onBatchLoaded(batch)
                        }
                    }
                    if (remoteChannels.isNotEmpty()) return@withContext remoteChannels
                } catch (e: Exception) {
                    Log.w("SaribRepository", "Xtream Live channels fetch fallback: ${e.message}")
                }
            }

            val allLocal = dao.getAllChannelsList()
            val cleanCatName = categoryName.trim()
            val matched = allLocal.filter {
                it.categoryId.equals(categoryId, ignoreCase = true) ||
                it.categoryName.equals(categoryId, ignoreCase = true) ||
                (cleanCatName.isNotBlank() && it.categoryName.equals(cleanCatName, ignoreCase = true)) ||
                (cleanCatName.isNotBlank() && it.categoryName.trim().equals(cleanCatName, ignoreCase = true)) ||
                it.categoryId.equals("m3u_cat_" + Math.abs(cleanCatName.hashCode())) ||
                (cleanCatName.isNotBlank() && (it.categoryName.contains(cleanCatName, ignoreCase = true) || cleanCatName.contains(it.categoryName, ignoreCase = true)))
            }
            if (matched.isNotEmpty() && !forceRefresh) {
                val mapped = matched.map { it.toModel() }
                onBatchLoaded(mapped)
                return@withContext mapped
            }

            emptyList()
        } catch (e: Exception) {
            Log.e("SaribRepository", "Error fetching channels for category $categoryId: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun getMoviesForCategoryOnDemand(
        categoryId: String?,
        onBatchLoaded: suspend (List<MediaItem>) -> Unit = {}
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val cleanCatId = categoryId?.removePrefix("vod_")?.removePrefix("m3u_mov_cat_") ?: ""

            val localMovies = if (categoryId.isNullOrBlank() || categoryId == "all" || categoryId == "all_movies") {
                dao.getMediaListByType("MOVIE")
            } else {
                val allLocal = dao.getMediaListByType("MOVIE")
                allLocal.filter {
                    it.genre.equals(categoryId, ignoreCase = true) ||
                    it.genre.equals("vod_$cleanCatId", ignoreCase = true) ||
                    (cleanCatId.isNotBlank() && it.genre.equals(cleanCatId, ignoreCase = true))
                }
            }

            if (localMovies.isNotEmpty()) {
                val mapped = localMovies.map { it.toModel() }
                onBatchLoaded(mapped)
            }

            val client = getVodClientForCategory(categoryId)
            val remoteMovies = client.fetchVodStreams(
                categoryId = cleanCatId.ifBlank { categoryId },
                batchSize = 25
            ) { batch ->
                if (batch.isNotEmpty()) {
                    dao.insertMediaItems(batch.map { it.toEntity() })
                    onBatchLoaded(batch)
                }
            }
            if (remoteMovies.isNotEmpty()) return@withContext remoteMovies

            if (localMovies.isNotEmpty()) return@withContext localMovies.map { it.toModel() }
            emptyList()
        } catch (e: Exception) {
            Log.e("SaribRepository", "Error fetching movies for category $categoryId: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun getSeriesForCategoryOnDemand(
        categoryId: String?,
        onBatchLoaded: suspend (List<MediaItem>) -> Unit = {}
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val cleanCatId = categoryId?.removePrefix("series_") ?: ""
            val localSeries = dao.getMediaListByType("SERIES").filter {
                if (categoryId.isNullOrBlank() || categoryId == "all" || categoryId == "all_series") true
                else {
                    it.genre.equals(categoryId, ignoreCase = true) ||
                    it.genre.equals("series_$cleanCatId", ignoreCase = true) ||
                    (cleanCatId.isNotBlank() && it.genre.equals(cleanCatId, ignoreCase = true))
                }
            }
            if (localSeries.isNotEmpty()) {
                onBatchLoaded(localSeries.map { it.toModel() })
            }

            val client = getSeriesClientForCategory(categoryId)
            var remoteSeries = client.fetchSeries(
                categoryId = cleanCatId.ifBlank { categoryId },
                batchSize = 25
            ) { batch ->
                if (batch.isNotEmpty()) {
                    dao.insertMediaItems(batch.map { it.toEntity() })
                    onBatchLoaded(batch)
                }
            }
            if (remoteSeries.isEmpty() && client != seriesXtreamClient) {
                remoteSeries = seriesXtreamClient.fetchSeries(
                    categoryId = cleanCatId.ifBlank { categoryId },
                    batchSize = 25
                ) { batch ->
                    if (batch.isNotEmpty()) {
                        dao.insertMediaItems(batch.map { it.toEntity() })
                        onBatchLoaded(batch)
                    }
                }
            }
            if (remoteSeries.isNotEmpty()) return@withContext remoteSeries
            if (localSeries.isNotEmpty()) return@withContext localSeries.map { it.toModel() }
            emptyList()
        } catch (e: Exception) {
            Log.e("SaribRepository", "Error fetching series for category $categoryId: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun refreshSliders() = withContext(Dispatchers.IO) {
        try {
            val remoteSliders = firebaseStreamManager.fetchSliders()
            if (remoteSliders.isNotEmpty()) _heroSliders.value = remoteSliders
        } catch (e: Exception) {
            Log.e("SaribRepository", "Error refreshing sliders: ${e.message}", e)
        }
    }

    suspend fun fetchMatchesForDay(dayOffset: Int = 0): List<MatchItem> = withContext(Dispatchers.IO) {
        try {
            val targetDateStr = matchesClient.getDateString(dayOffset)
            val manualMatchesDeferred = async { firebaseStreamManager.fetchManualMatches() }
            val overridesDeferred = async { firebaseStreamManager.fetchMatchStreamOverrides() }

            val manualMatches = manualMatchesDeferred.await()
            val streamOverrides = overridesDeferred.await()

            var matches = mutableListOf<MatchItem>()

            if (dayOffset == 0) {
                val firebaseJsonUrl = firebaseStreamManager.fetchMatchesJsonUrlFromFirebase()
                val jsonUrl = firebaseJsonUrl.ifBlank {
                    currentRemoteConfig.matchesJsonUrl.ifBlank {
                        "https://raw.githubusercontent.com/azalkmzc-lab/sarib-TV-2/refs/heads/main/data.json"
                    }
                }
                val urlMatches = matchesClient.fetchMatchesFromUrl(jsonUrl)
                if (urlMatches.isNotEmpty()) {
                    matches.addAll(urlMatches)
                } else {
                    try {
                        val assetJson = context.assets.open("data.json").bufferedReader().use { it.readText() }
                        matches.addAll(matchesClient.parseMatchesJson(assetJson))
                    } catch (_: Exception) {}
                }
                if (matches.isEmpty()) matches.addAll(matchesClient.fetchMatches(0))
            } else {
                val dayMatches = matchesClient.fetchMatches(dayOffset)
                if (dayMatches.isNotEmpty()) matches.addAll(dayMatches)
            }

            val relevantManual = manualMatches.filter { m ->
                val d = m.matchDate.trim()
                when (dayOffset) {
                    -1 -> d == targetDateStr || d.contains("أمس") || d.contains("yesterday", ignoreCase = true)
                    1 -> d == targetDateStr || d.contains("غد") || d.contains("tomorrow", ignoreCase = true)
                    else -> d.isBlank() || d == targetDateStr || d.contains("اليوم") || d.contains("today", ignoreCase = true)
                }
            }

            val enrichedMatches = matches.mapIndexed { index, match ->
                applyMatchOverride(match, index + 1, streamOverrides)
            }

            val combined = (relevantManual + enrichedMatches).distinctBy { it.id }
            if (combined.isNotEmpty()) dao.insertMatches(combined.map { it.toEntity() })
            combined
        } catch (e: Exception) {
            Log.e("SaribRepository", "Error fetching matches for day $dayOffset: ${e.message}", e)
            dao.getAllMatchesList().map { it.toModel() }
        }
    }

    suspend fun fetchMatchLineups(fixtureId: String) = matchesClient.fetchLineups(fixtureId)
    suspend fun fetchMatchEvents(fixtureId: String) = matchesClient.fetchEvents(fixtureId)
    suspend fun fetchMatchStatistics(fixtureId: String) = matchesClient.fetchStatistics(fixtureId)

    private fun applyMatchOverride(match: MatchItem, matchNumber: Int, overrides: List<MatchStreamOverride>): MatchItem {
        val override = overrides.firstOrNull { ov ->
            ov.isEnabled && (
                ov.matchKey.equals(match.id, ignoreCase = true) ||
                ov.matchKey.equals(match.id.removePrefix("apif_"), ignoreCase = true) ||
                ov.matchKey.equals(match.id.removePrefix("fb_match_"), ignoreCase = true) ||
                ov.matchKey.equals("match_$matchNumber", ignoreCase = true) ||
                ov.matchKey.equals("match$matchNumber", ignoreCase = true) ||
                ov.matchKey.equals("$matchNumber", ignoreCase = true)
            )
        } ?: return match

        val newS1 = if (override.server1.isNotBlank()) override.server1 else match.server1
        val newS2 = if (override.server2.isNotBlank()) override.server2 else match.server2
        val newS3 = if (override.server3.isNotBlank()) override.server3 else match.server3
        val newS4 = if (override.server4.isNotBlank()) override.server4 else match.server4
        val newS5 = if (override.server5.isNotBlank()) override.server5 else match.server5
        val newStreamUrl = if (override.streamUrl.isNotBlank()) override.streamUrl else listOf(newS1, newS2, newS3, newS4, newS5, match.streamUrl).firstOrNull { it.isNotBlank() } ?: match.streamUrl

        return match.copy(
            streamUrl = newStreamUrl,
            server1 = newS1,
            server2 = newS2,
            server3 = newS3,
            server4 = newS4,
            server5 = newS5,
            commentator = if (override.commentator.isNotBlank()) override.commentator else match.commentator,
            channelName = if (override.channelName.isNotBlank()) override.channelName else match.channelName,
            status = if (override.status.isNotBlank()) override.status else match.status,
            isLive = match.isLive || newStreamUrl.isNotBlank()
        )
    }

    suspend fun fetchNews(): List<NewsArticle> = withContext(Dispatchers.IO) {
        try {
            val apiUrl = if (currentRemoteConfig.isNewsApiEnabled) currentRemoteConfig.newsApiUrl else ""
            val articles = firebaseStreamManager.fetchNews(apiUrl)
            if (articles.isNotEmpty()) _newsList.value = articles
            articles
        } catch (e: Exception) {
            _newsList.value
        }
    }

    fun getHeroBanner(): HeroBannerItem {
        return _heroSliders.value.firstOrNull() ?: HeroBannerItem(
            id = "hero_default",
            title = currentRemoteConfig.heroTitle,
            subtitle = currentRemoteConfig.heroSubtitle,
            backdropUrl = "",
            badge = "حصري",
            genreTags = listOf("مسلسل", "دراما", "رعب"),
            streamUrl = currentRemoteConfig.heroStreamUrl,
            contentType = ContentType.SERIES,
            isLive = false,
            sortOrder = 0,
            isActive = true
        )
    }

    fun getAllCategories(): Flow<List<ChannelCategory>> {
        return dao.getAllCategories().map { list ->
            val filtered = list.filter { it.name.isNotBlank() && it.categoryType !in listOf("movies", "vod", "series") }
                .map { it.toModel() }
            val totalCount = dao.getChannelsCount()
            if (totalCount > 0) {
                val allChannelsCategory = ChannelCategory(
                    id = "all",
                    name = "جميع القنوات المتاحة",
                    subtitle = "$totalCount قناة متوفرة",
                    channelCount = totalCount,
                    iconUrl = "",
                    categoryType = "live",
                    gradientColorHex = "#E50914"
                )
                listOf(allChannelsCategory) + filtered
            } else {
                filtered
            }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getDefaultM3uUrl(): String = currentRemoteConfig.m3uPlaylistUrl

    suspend fun importM3uPlaylist(url: String, name: String = ""): Result<Int> = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return@withContext Result.failure(Exception("يرجى إدخال رابط باقة M3U / M3U8 صالح"))
        try {
            val playlistName = name.trim().ifBlank { "باقة قنوات M3U8" }
            val parsed = com.example.util.M3uPlaylistParser.parseFromUrl(cleanUrl, playlistName)
            if (parsed.channels.isEmpty() && parsed.movies.isEmpty()) {
                return@withContext Result.failure(Exception("لم يتم العثور على أي قنوات صالحة في هذا الرابط."))
            }
            com.example.data.local.AppPreferences(context).addCustomM3u(cleanUrl, playlistName)
            if (parsed.categories.isNotEmpty()) dao.insertCategories(parsed.categories.map { it.toEntity() })
            if (parsed.channels.isNotEmpty()) parsed.channels.chunked(250).forEach { dao.insertChannels(it.map { c -> c.toEntity() }) }
            if (parsed.movies.isNotEmpty()) parsed.movies.chunked(250).forEach { dao.insertMediaItems(it.map { m -> m.toEntity() }) }
            Result.success(parsed.channels.size + parsed.movies.size)
        } catch (e: Exception) {
            Result.failure(Exception(e.message ?: "فشل في سحب القنوات من الرابط"))
        }
    }

    fun getEntertainmentCategories(): Flow<List<ChannelCategory>> = dao.getCategoriesByTypes(listOf("movies", "vod", "series", "entertainment", "anime")).map { it.filter { c -> c.name.isNotBlank() }.map { c -> c.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getVodCategories(): Flow<List<ChannelCategory>> = dao.getCategoriesByTypes(listOf("movies", "vod")).map { it.filter { c -> c.name.isNotBlank() }.map { c -> c.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getSeriesCategories(): Flow<List<ChannelCategory>> = dao.getCategoriesByType("series").map { it.filter { c -> c.name.isNotBlank() }.map { c -> c.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getChannelsByCategory(categoryId: String): Flow<List<ChannelItem>> = dao.getChannelsByCategory(categoryId).map { it.map { c -> c.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getMostWatchedChannels(): Flow<List<ChannelItem>> = dao.getMostWatchedChannels().map { it.map { c -> c.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getAllChannels(): Flow<List<ChannelItem>> = dao.getAllChannels().map { it.map { c -> c.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun searchChannels(query: String): Flow<List<ChannelItem>> = dao.searchChannels(query).map { it.map { c -> c.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getAllMatches(): Flow<List<MatchItem>> = dao.getAllMatches().map { it.map { m -> m.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getMatchesByDate(date: String): Flow<List<MatchItem>> = dao.getMatchesByDate(date).map { it.map { m -> m.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getMediaByType(type: ContentType): Flow<List<MediaItem>> = dao.getMediaByType(type.name).map { it.map { m -> m.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getTopMedia(): Flow<List<MediaItem>> = dao.getTopMedia().map { it.map { m -> m.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun searchMedia(query: String): Flow<List<MediaItem>> = dao.searchMedia(query).map { it.map { m -> m.toModel() } }.distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getFavorites(): Flow<List<FavoriteEntity>> = dao.getAllFavorites().distinctUntilChanged().flowOn(Dispatchers.IO)
    fun getWatchHistory(): Flow<List<com.example.data.local.WatchHistoryEntity>> = dao.getWatchHistory().distinctUntilChanged().flowOn(Dispatchers.IO)

    suspend fun addToWatchHistory(id: String, title: String, subtitle: String = "", posterUrl: String = "", streamUrl: String = "", contentType: String = "MOVIE", progressMs: Long = 0L, durationMs: Long = 0L) = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext
        val itemId = id.ifBlank { title }
        val existing = dao.getWatchHistoryById(itemId)
        dao.insertWatchHistory(
            com.example.data.local.WatchHistoryEntity(
                id = itemId,
                title = title,
                subtitle = subtitle,
                posterUrl = posterUrl.ifBlank { existing?.posterUrl ?: "" },
                streamUrl = streamUrl.ifBlank { existing?.streamUrl ?: "" },
                contentType = contentType,
                watchedAt = System.currentTimeMillis(),
                progressMs = if (progressMs > 0L) progressMs else (existing?.progressMs ?: 0L),
                durationMs = if (durationMs > 0L) durationMs else (existing?.durationMs ?: 0L)
            )
        )
    }

    suspend fun getWatchHistoryItem(id: String) = withContext(Dispatchers.IO) { dao.getWatchHistoryById(id) }
    suspend fun updateWatchProgress(id: String, progressMs: Long, durationMs: Long) = withContext(Dispatchers.IO) { if (id.isNotBlank()) dao.updateWatchProgress(id, progressMs, durationMs) }
    suspend fun deleteWatchHistoryById(id: String) = withContext(Dispatchers.IO) { dao.deleteWatchHistoryById(id) }
    suspend fun clearWatchHistory() = withContext(Dispatchers.IO) { dao.clearWatchHistory() }

    suspend fun toggleFavorite(itemId: String, title: String, subtitle: String, type: String, streamUrl: String, isFav: Boolean) = withContext(Dispatchers.IO) {
        if (isFav) dao.removeFavorite(itemId) else dao.addFavorite(FavoriteEntity(itemId = itemId, itemType = type, title = title, subtitle = subtitle, imageUrl = "", streamUrl = streamUrl))
    }

    fun isFavorite(id: String): Flow<Boolean> = dao.isFavorite(id).flowOn(Dispatchers.IO)

    suspend fun getSeriesDetails(seriesId: String): com.example.data.model.SeriesDetail? = withContext(Dispatchers.IO) {
        val detail = seriesXtreamClient.fetchSeriesDetails(seriesId)
        if (detail != null && detail.seasons.isNotEmpty()) return@withContext detail
        val mainDetail = xtreamClient.fetchSeriesDetails(seriesId)
        if (mainDetail != null && mainDetail.seasons.isNotEmpty()) return@withContext mainDetail
        for ((_, catClient) in categorySeriesClients) {
            val catDetail = catClient.fetchSeriesDetails(seriesId)
            if (catDetail != null && catDetail.seasons.isNotEmpty()) return@withContext catDetail
        }
        detail ?: mainDetail
    }

    suspend fun loadBundledAssets() = withContext(Dispatchers.IO) {
        try {
            if (dao.getAllChannelsList().isEmpty()) {
                val channels = firebaseStreamManager.fetchCustomChannels()
                if (channels.isNotEmpty()) {
                    dao.insertChannels(channels.map { it.toEntity() })
                    val categories = channels.map { ch ->
                        ChannelCategory(id = ch.categoryId, name = ch.categoryName, subtitle = "بث مباشر سريع CDN", categoryType = "live")
                    }.distinctBy { it.id }
                    dao.insertCategories(categories.map { it.toEntity() })
                }
            }
            if (dao.getAllMatchesList().isEmpty()) {
                try {
                    val assetJson = context.assets.open("data.json").bufferedReader().use { it.readText() }
                    val assetMatches = matchesClient.parseMatchesJson(assetJson)
                    if (assetMatches.isNotEmpty()) dao.insertMatches(assetMatches.map { it.toEntity() })
                } catch (_: Exception) {}
            }
        } catch (e: Exception) {
            Log.w("SaribRepository", "Initial load note: ${e.message}")
        }
    }

    suspend fun getCachedChannelsForCategory(categoryId: String, categoryName: String): List<ChannelItem> = withContext(Dispatchers.IO) {
        try {
            if (categoryId.isBlank() || categoryId == "all" || categoryId == "custom") return@withContext dao.getAllChannelsList().map { it.toModel() }
            val list = dao.getChannelsListByCategory(categoryId)
            if (list.isNotEmpty()) return@withContext list.map { it.toModel() }
            val cleanCatName = categoryName.trim()
            if (cleanCatName.isNotBlank()) {
                val byName = dao.getChannelsByCategoryOrName(categoryId, cleanCatName)
                if (byName.isNotEmpty()) return@withContext byName.map { it.toModel() }
            }
        } catch (_: Exception) {}
        emptyList()
    }

    suspend fun getCachedMediaForCategory(categoryId: String?, isSeries: Boolean): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val type = if (isSeries) "SERIES" else "MOVIE"
            val cleanCatId = categoryId?.removePrefix("vod_")?.removePrefix("series_")?.removePrefix("m3u_mov_cat_") ?: ""
            val local = dao.getMediaListByType(type)
            if (categoryId.isNullOrBlank() || categoryId == "all" || categoryId == "all_movies" || categoryId == "all_series") return@withContext local.map { it.toModel() }
            local.filter {
                it.genre.equals(categoryId, ignoreCase = true) ||
                (cleanCatId.isNotBlank() && it.genre.equals(cleanCatId, ignoreCase = true))
            }.map { it.toModel() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun clearAllCache() = withContext(Dispatchers.IO) {
        dao.clearAllChannels()
        dao.clearAllCategories()
        dao.clearAllMatches()
        dao.clearAllMedia()
    }
}

fun CategoryEntity.toModel() = ChannelCategory(id, name, subtitle, channelCount, iconUrl, categoryType, gradientColorHex)
fun ChannelCategory.toEntity() = CategoryEntity(id, name, subtitle, channelCount, iconUrl, categoryType, gradientColorHex)
fun ChannelEntity.toModel() = ChannelItem(id, name, categoryId, categoryName, logoUrl, streamUrl, backupUrl, country, language, isFavorite, isEnabled, sortOrder, viewsCount)
fun ChannelItem.toEntity() = ChannelEntity(id, name, categoryId, categoryName, logoUrl, streamUrl, backupUrl, country, language, isFavorite, isEnabled, sortOrder, viewsCount)
fun MatchEntity.toModel() = MatchItem(id, leagueName, leagueIconUrl, homeTeam, homeLogoUrl, awayTeam, awayLogoUrl, matchTime, matchDate, status, homeScore, awayScore, streamUrl, isLive, isFavorite)
fun MatchItem.toEntity() = MatchEntity(id, leagueName, leagueIconUrl, homeTeam, homeLogoUrl, awayTeam, awayLogoUrl, matchTime, matchDate, status, homeScore, awayScore, streamUrl, isLive, isFavorite)
fun MediaEntity.toModel() = MediaItem(id, title, posterUrl, backdropUrl, ContentType.valueOf(type), year, rating, genre, description, duration, seasonsCount, episodesCount, streamUrl, isTop, topRank, isFavorite)
fun MediaItem.toEntity() = MediaEntity(id, title, posterUrl, backdropUrl, type.name, year, rating, genre, description, duration, seasonsCount, episodesCount, streamUrl, isTop, topRank, isFavorite)

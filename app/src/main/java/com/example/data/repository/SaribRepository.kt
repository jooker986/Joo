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
            // 0. Load bundled offline assets immediately (0ms instant startup)
            loadBundledAssets()

            // 1. Security Check
            val securityStatus = SecurityChecker.performSecurityAudit(context)
            if (!securityStatus.isSecure) {
                Log.w("SaribRepository", "Security issue detected: ${securityStatus.message}")
                return@withContext Result.failure(Exception(securityStatus.message))
            }

            // 2. Fetch remote config from Firebase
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
                    Log.i("SaribRepository", "Applied dedicated matches API key from Firebase: ${dedicatedApiKey.take(6)}***")
                }
                Log.d("SaribRepository", "Applied remote config from Firebase: host=${firebaseConfig.serverHost}")
            } catch (e: Exception) {
                Log.w("SaribRepository", "Could not load Firebase config: ${e.message}")
            }

            // 3. Fetch Firebase Sliders non-blocking in background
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

            // 4. Quick Non-Blocking Light-Sync for Splash Screen (Instant Entry < 300ms)
            // Launch progressive streaming sync in background immediately
            kotlinx.coroutines.CoroutineScope(Dispatchers.IO).launch {
                // Preload matches for all 3 days in background so yesterday, today, tomorrow are instantly available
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
                // 1. PHASE 1: Live & M3U Channel Categories ONLY (Progressive Instant Streaming)
                launch {
                    try {
                        // Custom Firebase categories first
                        val customCats = firebaseStreamManager.fetchCustomCategories()
                        if (customCats.isNotEmpty()) {
                            dao.insertCategories(customCats.map { it.toEntity() })
                        }
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "Custom categories sync error: ${e.message}")
                    }

                    try {
                        // Xtream Live Categories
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
                        // M3U Playlist Categories ONLY (Lightweight streaming without loading heavy video streams)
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
                                    if (bCats.isNotEmpty()) {
                                        dao.insertCategories(bCats.map { it.toEntity() })
                                    }
                                    if (bChs.isNotEmpty()) {
                                        dao.insertChannels(bChs.map { it.toEntity() })
                                    }
                                    if (bMCats.isNotEmpty()) {
                                        dao.insertCategories(bMCats.map { it.toEntity() })
                                    }
                                    if (bMovs.isNotEmpty()) {
                                        dao.insertMediaItems(bMovs.map { it.toEntity() })
                                    }
                                }
                            } catch (e: Exception) {
                                Log.w("SaribRepository", "Error progressive streaming M3U $url: ${e.message}")
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "M3U category streaming sync error: ${e.message}")
                    }
                }

                // 2. VOD & Series Categories + Initial Streams (Immediate Progressive Push)
                launch {
                    try {
                        val customMovieCats = firebaseStreamManager.fetchCustomMovieCategories()
                        if (customMovieCats.isNotEmpty()) {
                            dao.insertCategories(customMovieCats.map { it.toEntity() })
                        }
                        val customMovies = firebaseStreamManager.fetchCustomMovies(currentRemoteConfig.moviesApiUrl)
                        if (customMovies.isNotEmpty()) {
                            dao.insertMediaItems(customMovies.map { it.toEntity() })
                        }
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
                        Log.w("SaribRepository", "VOD/Series progressive sync error: ${e.message}")
                    }
                }

                // 3. Matches & Top Content (Background streaming)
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

                // 4. News & Sliders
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

            // On-Demand fetch from Xtream Live if category is from Live Xtream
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
                    if (remoteChannels.isNotEmpty()) {
                        return@withContext remoteChannels
                    }
                } catch (e: Exception) {
                    Log.w("SaribRepository", "Xtream Live channels fetch fallback: ${e.message}")
                }
            }

            // Strict & Fuzzy match from cached Room channels for this category only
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

            // On-Demand fetch from M3U / M3U8 Sources if it's an M3U category or not yet in Room
            val isM3uCategory = categoryId.startsWith("m3u_") || !isXtreamCategory || cleanCatName.isNotBlank()
            if (isM3uCategory) {
                try {
                    val m3uSources = firebaseStreamManager.fetchM3uSources()
                    val sourcesToQuery = mutableListOf<Pair<String, String>>()
                    if (currentRemoteConfig.m3uPlaylistUrl.isNotBlank()) {
                        sourcesToQuery.add(Pair(currentRemoteConfig.m3uPlaylistUrl, "باقة القنوات المباشرة"))
                    }
                    for (src in m3uSources) {
                        if (src.url.isNotBlank() && src.isEnabled) {
                            sourcesToQuery.add(Pair(src.url, src.name.ifBlank { "باقة M3U سحابية" }))
                        }
                    }
                    try {
                        val userM3uList = com.example.data.local.AppPreferences(context).getCustomM3uList()
                        for (userSrc in userM3uList) {
                            if (userSrc.first.isNotBlank()) {
                                sourcesToQuery.add(Pair(userSrc.first, userSrc.second))
                            }
                        }
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "Error reading custom M3U: ${e.message}")
                    }

                    if (sourcesToQuery.isNotEmpty()) {
                        val onDemandChannels = com.example.util.M3uPlaylistParser.fetchChannelsForCategoryStreaming(
                            sources = sourcesToQuery.distinctBy { it.first },
                            targetCategoryId = categoryId,
                            targetCategoryName = cleanCatName,
                            batchSize = 15
                        ) { batch ->
                            if (batch.isNotEmpty()) {
                                dao.insertChannels(batch.map { it.toEntity() })
                                onBatchLoaded(batch)
                            }
                        }
                        if (onDemandChannels.isNotEmpty()) {
                            dao.insertChannels(onDemandChannels.map { it.toEntity() })
                            return@withContext onDemandChannels
                        }
                    }
                } catch (e: Exception) {
                    Log.w("SaribRepository", "M3U on-demand category fetch note: ${e.message}")
                }
            }

            if (matched.isNotEmpty()) {
                val mapped = matched.map { it.toModel() }
                onBatchLoaded(mapped)
                return@withContext mapped
            }

            // Check if items were saved in media_items table (e.g. VOD/Movie M3U items)
            try {
                val mediaLocal = dao.getAllMediaList()
                val matchedMedia = mediaLocal.filter {
                    it.genre.equals(categoryId, ignoreCase = true) ||
                    (cleanCatName.isNotBlank() && it.genre.equals(cleanCatName, ignoreCase = true)) ||
                    (cleanCatName.isNotBlank() && (it.genre.contains(cleanCatName, ignoreCase = true) || cleanCatName.contains(it.genre, ignoreCase = true))) ||
                    it.id.startsWith("m3u_mov_${cleanCatName}")
                }
                if (matchedMedia.isNotEmpty()) {
                    val asChannels = matchedMedia.map { m ->
                        ChannelItem(
                            id = m.id,
                            name = m.title,
                            categoryId = categoryId,
                            categoryName = if (cleanCatName.isNotBlank()) cleanCatName else m.genre,
                            logoUrl = m.posterUrl,
                            streamUrl = m.streamUrl,
                            backupUrl = "",
                            country = "سحابي Cloud",
                            language = "العربية",
                            isFavorite = m.isFavorite,
                            isEnabled = true,
                            sortOrder = 0,
                            viewsCount = 1500
                        )
                    }
                    onBatchLoaded(asChannels)
                    return@withContext asChannels
                }
            } catch (e: Exception) {
                Log.w("SaribRepository", "Media to channels fallback note: ${e.message}")
            }

            // Check local bundled assets/channels.json as guaranteed fallback
            try {
                val assetJson = context.assets.open("channels.json").bufferedReader().use { it.readText() }.trim()
                if (assetJson.isNotEmpty() && assetJson.startsWith("{")) {
                    val jsonObj = org.json.JSONObject(assetJson)
                    val arr = jsonObj.optJSONArray("channels")
                    if (arr != null && arr.length() > 0) {
                        val assetChannels = mutableListOf<ChannelItem>()
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val g = obj.optString("group", "").trim()
                            val name = obj.optString("name", "")
                            val url = obj.optString("url", "")
                            val logo = obj.optString("logo", "")
                            val matchesGroup = (cleanCatName.isNotBlank() && g.equals(cleanCatName, ignoreCase = true)) ||
                                    (cleanCatName.isNotBlank() && (g.contains(cleanCatName, ignoreCase = true) || cleanCatName.contains(g, ignoreCase = true))) ||
                                    (categoryId.isNotBlank() && (categoryId == "fb_cat_" + Math.abs(g.hashCode()) || categoryId.equals(g, ignoreCase = true)))
                            if (matchesGroup && url.isNotBlank()) {
                                assetChannels.add(
                                    ChannelItem(
                                        id = "asset_ch_${i}_${Math.abs(url.hashCode())}",
                                        name = name,
                                        categoryId = categoryId,
                                        categoryName = g,
                                        logoUrl = logo,
                                        streamUrl = url,
                                        backupUrl = "",
                                        country = "سحابي Cloud",
                                        language = "العربية",
                                        isFavorite = false,
                                        isEnabled = true,
                                        sortOrder = i,
                                        viewsCount = 1500
                                    )
                                )
                            }
                        }
                        if (assetChannels.isNotEmpty()) {
                            dao.insertChannels(assetChannels.map { it.toEntity() })
                            onBatchLoaded(assetChannels)
                            return@withContext assetChannels
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("SaribRepository", "Asset fallback note: ${e.message}")
            }

            if (categoryChannels.isNotEmpty()) {
                val mapped = categoryChannels.map { it.toModel() }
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
            
            // Check local Room cache first for this specific category
            val localMovies = if (categoryId.isNullOrBlank() || categoryId == "all" || categoryId == "all_movies") {
                dao.getMediaListByType("MOVIE")
            } else {
                val allLocal = dao.getMediaListByType("MOVIE")
                allLocal.filter {
                    it.genre.equals(categoryId, ignoreCase = true) ||
                    it.genre.equals("vod_$cleanCatId", ignoreCase = true) ||
                    (cleanCatId.isNotBlank() && it.genre.equals(cleanCatId, ignoreCase = true)) ||
                    it.id.startsWith("m3u_mov_cat_${cleanCatId}_")
                }
            }

            if (localMovies.isNotEmpty()) {
                val mapped = localMovies.map { it.toModel() }
                onBatchLoaded(mapped)
            }

            // If category is an Xtream category (numeric or standard Xtream format), query dedicated/per-category Xtream account
            val isXtreamCategory = categoryId != null && !categoryId.startsWith("m3u_") && !categoryId.startsWith("fb_")
            if (isXtreamCategory) {
                try {
                    val client = getVodClientForCategory(categoryId)
                    val remoteMovies = client.fetchVodStreams(
                        categoryId = cleanCatId.ifBlank { categoryId },
                        batchSize = 20
                    ) { batch ->
                        if (batch.isNotEmpty()) {
                            dao.insertMediaItems(batch.map { it.toEntity() })
                            onBatchLoaded(batch)
                        }
                    }
                    if (remoteMovies.isNotEmpty()) {
                        return@withContext remoteMovies
                    }
                } catch (e: Exception) {
                    Log.w("SaribRepository", "Xtream VOD fetch fallback: ${e.message}")
                }
            }

            if (localMovies.isNotEmpty()) {
                return@withContext localMovies.map { it.toModel() }
            }

            // For general movies list or if category is "all", allow fetching general custom movies
            if (categoryId.isNullOrBlank() || categoryId == "all" || categoryId == "all_movies") {
                val customMovies = firebaseStreamManager.fetchCustomMovies(currentRemoteConfig.moviesApiUrl)
                if (customMovies.isNotEmpty()) {
                    dao.insertMediaItems(customMovies.map { it.toEntity() })
                    onBatchLoaded(customMovies)
                    return@withContext customMovies
                }
            }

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
                batchSize = 20
            ) { batch ->
                if (batch.isNotEmpty()) {
                    dao.insertMediaItems(batch.map { it.toEntity() })
                    onBatchLoaded(batch)
                }
            }
            if (remoteSeries.isEmpty() && client != seriesXtreamClient) {
                remoteSeries = seriesXtreamClient.fetchSeries(
                    categoryId = cleanCatId.ifBlank { categoryId },
                    batchSize = 20
                ) { batch ->
                    if (batch.isNotEmpty()) {
                        dao.insertMediaItems(batch.map { it.toEntity() })
                        onBatchLoaded(batch)
                    }
                }
            }
            if (remoteSeries.isEmpty() && client != xtreamClient) {
                remoteSeries = xtreamClient.fetchSeries(
                    categoryId = cleanCatId.ifBlank { categoryId },
                    batchSize = 20
                ) { batch ->
                    if (batch.isNotEmpty()) {
                        dao.insertMediaItems(batch.map { it.toEntity() })
                        onBatchLoaded(batch)
                    }
                }
            }
            if (remoteSeries.isNotEmpty()) {
                dao.insertMediaItems(remoteSeries.map { it.toEntity() })
                return@withContext remoteSeries
            }
            if (localSeries.isNotEmpty()) {
                return@withContext localSeries.map { it.toModel() }
            }
            emptyList()
        } catch (e: Exception) {
            Log.e("SaribRepository", "Error fetching series for category $categoryId: ${e.message}", e)
            emptyList()
        }
    }

    suspend fun refreshSliders() = withContext(Dispatchers.IO) {
        try {
            val remoteSliders = firebaseStreamManager.fetchSliders()
            if (remoteSliders.isNotEmpty()) {
                _heroSliders.value = remoteSliders
            }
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
                    } catch (e: Exception) {
                        // asset fallback note
                    }
                }

                if (matches.isEmpty()) {
                    matches.addAll(matchesClient.fetchMatches(0))
                }
            } else {
                // Fetch matches for specific offset (Yesterday: -1, Tomorrow: +1)
                val dayMatches = matchesClient.fetchMatches(dayOffset)
                if (dayMatches.isNotEmpty()) {
                    matches.addAll(dayMatches)
                }

                // Also check if remote jsonUrl or bundled asset has matches matching this date
                val firebaseJsonUrl = firebaseStreamManager.fetchMatchesJsonUrlFromFirebase()
                val jsonUrl = firebaseJsonUrl.ifBlank { currentRemoteConfig.matchesJsonUrl }
                val extraMatches = mutableListOf<MatchItem>()
                if (jsonUrl.isNotBlank()) {
                    try {
                        extraMatches.addAll(matchesClient.fetchMatchesFromUrl(jsonUrl))
                    } catch (e: Exception) {
                        Log.w("SaribRepository", "Date-specific jsonUrl fetch note: ${e.message}")
                    }
                }
                if (extraMatches.isEmpty()) {
                    try {
                        val assetJson = context.assets.open("data.json").bufferedReader().use { it.readText() }
                        extraMatches.addAll(matchesClient.parseMatchesJson(assetJson))
                    } catch (e: Exception) {
                        // ignore asset note
                    }
                }

                val matchingDate = extraMatches.filter {
                    it.matchDate == targetDateStr ||
                    (dayOffset == -1 && (it.id.startsWith("yesterday") || it.matchDate.contains("أمس") || it.matchDate.contains("yesterday", ignoreCase = true))) ||
                    (dayOffset == 1 && (it.id.startsWith("tomorrow") || it.matchDate.contains("غد") || it.matchDate.contains("tomorrow", ignoreCase = true)))
                }
                if (matchingDate.isNotEmpty()) {
                    matches.addAll(matchingDate)
                }
            }

            // Filter manual matches that belong to this date or include all if matching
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
            if (combined.isNotEmpty()) {
                dao.insertMatches(combined.map { it.toEntity() })
            }
            combined
        } catch (e: Exception) {
            Log.e("SaribRepository", "Error fetching matches for day $dayOffset: ${e.message}", e)
            dao.getAllMatchesList().map { it.toModel() }
        }
    }

    suspend fun fetchMatchLineups(fixtureId: String): Pair<com.example.data.model.TeamLineup?, com.example.data.model.TeamLineup?> {
        return matchesClient.fetchLineups(fixtureId)
    }

    suspend fun fetchMatchEvents(fixtureId: String): List<com.example.data.model.MatchEventItem> {
        return matchesClient.fetchEvents(fixtureId)
    }

    suspend fun fetchMatchStatistics(fixtureId: String): List<com.example.data.model.MatchStatisticItem> {
        return matchesClient.fetchStatistics(fixtureId)
    }

    private fun applyMatchOverride(match: MatchItem, matchNumber: Int, overrides: List<MatchStreamOverride>): MatchItem {
        val override = overrides.firstOrNull { ov ->
            ov.isEnabled && (
                ov.matchKey.equals(match.id, ignoreCase = true) ||
                ov.matchKey.equals(match.id.removePrefix("apif_"), ignoreCase = true) ||
                ov.matchKey.equals(match.id.removePrefix("fb_match_"), ignoreCase = true) ||
                ov.matchKey.equals("match_$matchNumber", ignoreCase = true) ||
                ov.matchKey.equals("match$matchNumber", ignoreCase = true) ||
                ov.matchKey.equals("$matchNumber", ignoreCase = true) ||
                (ov.matchKey.isNotBlank() && (
                    match.homeTeam.contains(ov.matchKey, ignoreCase = true) ||
                    match.awayTeam.contains(ov.matchKey, ignoreCase = true)
                ))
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
            if (articles.isNotEmpty()) {
                _newsList.value = articles
            }
            articles
        } catch (e: Exception) {
            Log.e("SaribRepository", "Error fetching news: ${e.message}", e)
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

    // Filter out categories with empty titles / empty indicators, and prepend All Channels if available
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
                    gradientColorHex = "#0088FF"
                )
                listOf(allChannelsCategory) + filtered
            } else {
                filtered
            }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getDefaultM3uUrl(): String {
        return currentRemoteConfig.m3uPlaylistUrl
    }

    suspend fun importM3uPlaylist(url: String, name: String = ""): Result<Int> = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) {
            return@withContext Result.failure(Exception("يرجى إدخال رابط باقة M3U / M3U8 صالح"))
        }

        try {
            val playlistName = name.trim().ifBlank { "باقة قنوات M3U8" }
            val parsed = com.example.util.M3uPlaylistParser.parseFromUrl(cleanUrl, playlistName)
            val channels = parsed.channels
            val categories = parsed.categories

            if (channels.isEmpty() && parsed.movies.isEmpty()) {
                return@withContext Result.failure(Exception("لم يتم العثور على أي قنوات صالحة في هذا الرابط. تأكد من صحة الرابط وعمله."))
            }

            // Save to persistent user preferences
            val prefs = com.example.data.local.AppPreferences(context)
            prefs.addCustomM3u(cleanUrl, playlistName)

            // Insert into Room database in safe chunks
            if (categories.isNotEmpty()) {
                dao.insertCategories(categories.map { it.toEntity() })
            }
            if (channels.isNotEmpty()) {
                channels.chunked(250).forEach { chunk ->
                    dao.insertChannels(chunk.map { it.toEntity() })
                }
            }
            if (parsed.movies.isNotEmpty()) {
                parsed.movies.chunked(250).forEach { chunk ->
                    dao.insertMediaItems(chunk.map { it.toEntity() })
                }
            }

            val totalImported = channels.size + parsed.movies.size
            Log.i("SaribRepository", "Successfully imported $totalImported items from $cleanUrl")
            Result.success(totalImported)
        } catch (e: Exception) {
            Log.e("SaribRepository", "Error importing M3U playlist: ${e.message}", e)
            Result.failure(Exception(e.message ?: "فشل في سحب القنوات من الرابط"))
        }
    }

    fun getEntertainmentCategories(): Flow<List<ChannelCategory>> {
        return dao.getCategoriesByTypes(listOf("movies", "vod", "series", "entertainment", "anime")).map { list ->
            list.filter { it.name.isNotBlank() }.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getVodCategories(): Flow<List<ChannelCategory>> {
        return dao.getCategoriesByTypes(listOf("movies", "vod")).map { list ->
            list.filter { it.name.isNotBlank() }.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getSeriesCategories(): Flow<List<ChannelCategory>> {
        return dao.getCategoriesByType("series").map { list ->
            list.filter { it.name.isNotBlank() }.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getChannelsByCategory(categoryId: String): Flow<List<ChannelItem>> {
        return dao.getChannelsByCategory(categoryId).map { list ->
            list.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getMostWatchedChannels(): Flow<List<ChannelItem>> {
        return dao.getMostWatchedChannels().map { list ->
            list.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getAllChannels(): Flow<List<ChannelItem>> {
        return dao.getAllChannels().map { list ->
            list.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun searchChannels(query: String): Flow<List<ChannelItem>> {
        return dao.searchChannels(query).map { list ->
            list.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getAllMatches(): Flow<List<MatchItem>> {
        return dao.getAllMatches().map { list ->
            list.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getMatchesByDate(date: String): Flow<List<MatchItem>> {
        return dao.getMatchesByDate(date).map { list ->
            list.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getMediaByType(type: ContentType): Flow<List<MediaItem>> {
        return dao.getMediaByType(type.name).map { list ->
            list.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getTopMedia(): Flow<List<MediaItem>> {
        return dao.getTopMedia().map { list ->
            list.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun searchMedia(query: String): Flow<List<MediaItem>> {
        return dao.searchMedia(query).map { list ->
            list.map { it.toModel() }
        }.distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getFavorites(): Flow<List<FavoriteEntity>> {
        return dao.getAllFavorites().distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    fun getWatchHistory(): Flow<List<com.example.data.local.WatchHistoryEntity>> {
        return dao.getWatchHistory().distinctUntilChanged().flowOn(Dispatchers.IO)
    }

    suspend fun addToWatchHistory(
        id: String,
        title: String,
        subtitle: String = "",
        posterUrl: String = "",
        streamUrl: String = "",
        contentType: String = "MOVIE",
        progressMs: Long = 0L,
        durationMs: Long = 0L
    ) = withContext(Dispatchers.IO) {
        if (title.isBlank()) return@withContext
        val itemId = id.ifBlank { title }
        val existing = dao.getWatchHistoryById(itemId)
        val finalProgress = if (progressMs > 0L) progressMs else (existing?.progressMs ?: 0L)
        val finalDuration = if (durationMs > 0L) durationMs else (existing?.durationMs ?: 0L)
        dao.insertWatchHistory(
            com.example.data.local.WatchHistoryEntity(
                id = itemId,
                title = title,
                subtitle = subtitle,
                posterUrl = posterUrl.ifBlank { existing?.posterUrl ?: "" },
                streamUrl = streamUrl.ifBlank { existing?.streamUrl ?: "" },
                contentType = contentType,
                watchedAt = System.currentTimeMillis(),
                progressMs = finalProgress,
                durationMs = finalDuration
            )
        )
    }

    suspend fun getWatchHistoryItem(id: String): com.example.data.local.WatchHistoryEntity? = withContext(Dispatchers.IO) {
        dao.getWatchHistoryById(id)
    }

    suspend fun updateWatchProgress(id: String, progressMs: Long, durationMs: Long) = withContext(Dispatchers.IO) {
        if (id.isNotBlank()) {
            dao.updateWatchProgress(id, progressMs, durationMs)
        }
    }

    suspend fun deleteWatchHistoryById(id: String) = withContext(Dispatchers.IO) {
        dao.deleteWatchHistoryById(id)
    }

    suspend fun clearWatchHistory() = withContext(Dispatchers.IO) {
        dao.clearWatchHistory()
    }

    suspend fun toggleFavorite(itemId: String, title: String, subtitle: String, type: String, streamUrl: String, isFav: Boolean) {
        withContext(Dispatchers.IO) {
            if (isFav) {
                dao.removeFavorite(itemId)
            } else {
                dao.addFavorite(
                    FavoriteEntity(
                        itemId = itemId,
                        itemType = type,
                        title = title,
                        subtitle = subtitle,
                        imageUrl = "",
                        streamUrl = streamUrl
                    )
                )
            }
        }
    }

    fun isFavorite(id: String): Flow<Boolean> {
        return dao.isFavorite(id).flowOn(Dispatchers.IO)
    }

    suspend fun getSeriesDetails(seriesId: String): com.example.data.model.SeriesDetail? = withContext(Dispatchers.IO) {
        // 1. Try with dedicated seriesXtreamClient
        val detail = seriesXtreamClient.fetchSeriesDetails(seriesId)
        if (detail != null && detail.seasons.isNotEmpty()) return@withContext detail

        // 2. Try with main xtreamClient
        val mainDetail = xtreamClient.fetchSeriesDetails(seriesId)
        if (mainDetail != null && mainDetail.seasons.isNotEmpty()) return@withContext mainDetail

        // 3. Try with category-specific clients if available
        for ((_, catClient) in categorySeriesClients) {
            val catDetail = catClient.fetchSeriesDetails(seriesId)
            if (catDetail != null && catDetail.seasons.isNotEmpty()) return@withContext catDetail
        }

        detail ?: mainDetail
    }

    suspend fun loadBundledAssets() = withContext(Dispatchers.IO) {
        try {
            val count = dao.getAllChannelsList().size
            if (count == 0) {
                val channels = firebaseStreamManager.fetchCustomChannels()
                if (channels.isNotEmpty()) {
                    dao.insertChannels(channels.map { it.toEntity() })
                    val categories = channels.map { ch ->
                        com.example.data.model.ChannelCategory(
                            id = ch.categoryId,
                            name = ch.categoryName,
                            subtitle = "بث مباشر سريع CDN",
                            categoryType = "live"
                        )
                    }.distinctBy { it.id }
                    dao.insertCategories(categories.map { it.toEntity() })
                }
            }

            // Immediately seed matches from assets/data.json for instant 0ms startup
            val matchesCount = dao.getAllMatchesList().size
            if (matchesCount == 0) {
                try {
                    val assetJson = context.assets.open("data.json").bufferedReader().use { it.readText() }
                    val assetMatches = matchesClient.parseMatchesJson(assetJson)
                    if (assetMatches.isNotEmpty()) {
                        dao.insertMatches(assetMatches.map { it.toEntity() })
                    }
                } catch (e: Exception) {
                    Log.w("SaribRepository", "Initial matches load note: ${e.message}")
                }
            }
        } catch (e: Exception) {
            Log.w("SaribRepository", "Initial channels load note: ${e.message}")
        }
    }

    suspend fun getCachedChannelsForCategory(categoryId: String, categoryName: String): List<ChannelItem> = withContext(Dispatchers.IO) {
        try {
            if (categoryId.isBlank() || categoryId == "all" || categoryId == "custom") {
                return@withContext dao.getAllChannelsList().map { it.toModel() }
            }
            val list = dao.getChannelsListByCategory(categoryId)
            if (list.isNotEmpty()) return@withContext list.map { it.toModel() }
            val cleanCatName = categoryName.trim()
            if (cleanCatName.isNotBlank()) {
                val byName = dao.getChannelsByCategoryOrName(categoryId, cleanCatName)
                if (byName.isNotEmpty()) return@withContext byName.map { it.toModel() }
            }
        } catch (e: Exception) {
            Log.w("SaribRepository", "Error getting cached channels: ${e.message}")
        }
        emptyList()
    }

    suspend fun getCachedMediaForCategory(categoryId: String?, isSeries: Boolean): List<MediaItem> = withContext(Dispatchers.IO) {
        try {
            val type = if (isSeries) "SERIES" else "MOVIE"
            val cleanCatId = categoryId?.removePrefix("vod_")?.removePrefix("series_")?.removePrefix("m3u_mov_cat_") ?: ""
            val local = dao.getMediaListByType(type)
            if (categoryId.isNullOrBlank() || categoryId == "all" || categoryId == "all_movies" || categoryId == "all_series") {
                return@withContext local.map { it.toModel() }
            }
            local.filter {
                it.genre.equals(categoryId, ignoreCase = true) ||
                (cleanCatId.isNotBlank() && it.genre.equals(cleanCatId, ignoreCase = true)) ||
                it.id.startsWith("m3u_mov_cat_${cleanCatId}_")
            }.map { it.toModel() }
        } catch (e: Exception) {
            Log.w("SaribRepository", "Error getting cached media: ${e.message}")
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

// Extension converters
fun CategoryEntity.toModel() = ChannelCategory(id, name, subtitle, channelCount, iconUrl, categoryType, gradientColorHex)
fun ChannelCategory.toEntity() = CategoryEntity(id, name, subtitle, channelCount, iconUrl, categoryType, gradientColorHex)
fun ChannelEntity.toModel() = ChannelItem(id, name, categoryId, categoryName, logoUrl, streamUrl, backupUrl, country, language, isFavorite, isEnabled, sortOrder, viewsCount)
fun ChannelItem.toEntity() = ChannelEntity(id, name, categoryId, categoryName, logoUrl, streamUrl, backupUrl, country, language, isFavorite, isEnabled, sortOrder, viewsCount)
fun MatchEntity.toModel() = MatchItem(id, leagueName, leagueIconUrl, homeTeam, homeLogoUrl, awayTeam, awayLogoUrl, matchTime, matchDate, status, homeScore, awayScore, streamUrl, isLive, isFavorite)
fun MatchItem.toEntity() = MatchEntity(id, leagueName, leagueIconUrl, homeTeam, homeLogoUrl, awayTeam, awayLogoUrl, matchTime, matchDate, status, homeScore, awayScore, streamUrl, isLive, isFavorite)
fun MediaEntity.toModel() = MediaItem(id, title, posterUrl, backdropUrl, ContentType.valueOf(type), year, rating, genre, description, duration, seasonsCount, episodesCount, streamUrl, isTop, topRank, isFavorite)
fun MediaItem.toEntity() = MediaEntity(id, title, posterUrl, backdropUrl, type.name, year, rating, genre, description, duration, seasonsCount, episodesCount, streamUrl, isTop, topRank, isFavorite)

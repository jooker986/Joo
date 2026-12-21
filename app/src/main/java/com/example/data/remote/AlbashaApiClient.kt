package com.example.data.remote

import android.util.Log
import com.example.data.model.ChannelCategory
import com.example.data.model.ContentType
import com.example.data.model.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.TimeUnit

class AlbashaApiClient {
    companion object {
        private const val BASE_URL = "https://albashatv.site/api.php"
        private const val USER_AGENT = "Mozilla/5.0"

        private val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()
    }

    private fun postForm(params: Map<String, String>): String {
        return try {
            val formBuilder = FormBody.Builder()
            params.forEach { (k, v) -> formBuilder.add(k, v) }
            val request = Request.Builder()
                .url(BASE_URL)
                .addHeader("User-Agent", USER_AGENT)
                .post(formBuilder.build())
                .build()
            val response = client.newCall(request).execute()
            response.body?.string().orEmpty().trim()
        } catch (e: Exception) {
            Log.e("AlbashaApiClient", "POST error: ${e.message}", e)
            ""
        }
    }

    suspend fun fetchMovieCategories(): List<ChannelCategory> = withContext(Dispatchers.IO) {
        val body = postForm(mapOf("method" to "o3", "event" to "view"))
        parseCategories(body, prefix = "alb_vod_", type = "movies", subtitle = "أفلام ALBASHA")
    }

    suspend fun fetchSeriesCategories(): List<ChannelCategory> = withContext(Dispatchers.IO) {
        val body = postForm(mapOf("method" to "o4", "event" to "view"))
        parseCategories(body, prefix = "alb_ser_", type = "series", subtitle = "مسلسلات ALBASHA")
    }

    private fun parseCategories(
        jsonStr: String,
        prefix: String,
        type: String,
        subtitle: String
    ): List<ChannelCategory> {
        if (!jsonStr.startsWith("[")) return emptyList()
        val list = mutableListOf<ChannelCategory>()
        val colors = listOf("#E50914", "#B91C1C", "#DC2626", "#991B1B", "#7F1D1D")
        return try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", obj.optString("group_title", "")).trim()
                val img = obj.optString("img", obj.optString("logo", ""))
                if (title.isNotBlank()) {
                    list.add(
                        ChannelCategory(
                            id = "$prefix$title",
                            name = title,
                            subtitle = subtitle,
                            channelCount = 0,
                            iconUrl = img,
                            categoryType = type,
                            gradientColorHex = colors[i % colors.size]
                        )
                    )
                }
            }
            list
        } catch (e: Exception) {
            Log.e("AlbashaApiClient", "parseCategories error: ${e.message}")
            emptyList()
        }
    }

    suspend fun fetchMovies(
        groupTitle: String? = null,
        offset: Int = 0,
        limit: Int = 60
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val params = mutableMapOf(
            "method" to "o7",
            "event" to "view",
            "offset" to offset.toString(),
            "limit" to limit.toString()
        )
        if (!groupTitle.isNullOrBlank()) {
            params["group_title"] = groupTitle.removePrefix("alb_vod_")
        }
        val body = postForm(params)
        parseMedia(body, isSeries = false, fallbackGenre = groupTitle ?: "أفلام")
    }

    suspend fun fetchSeries(
        groupTitle: String? = null,
        offset: Int = 0,
        limit: Int = 60
    ): List<MediaItem> = withContext(Dispatchers.IO) {
        val params = mutableMapOf(
            "method" to "o8",
            "event" to "view",
            "offset" to offset.toString(),
            "limit" to limit.toString()
        )
        if (!groupTitle.isNullOrBlank()) {
            params["group_title"] = groupTitle.removePrefix("alb_ser_")
        }
        val body = postForm(params)
        parseMedia(body, isSeries = true, fallbackGenre = groupTitle ?: "مسلسلات")
    }

    private fun parseMedia(
        jsonStr: String,
        isSeries: Boolean,
        fallbackGenre: String
    ): List<MediaItem> {
        if (!jsonStr.startsWith("[")) return emptyList()
        val list = mutableListOf<MediaItem>()
        return try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", i.toString())
                val name = obj.optString("name", obj.optString("title", "")).trim()
                val logo = obj.optString("logo", obj.optString("img", ""))
                val url = obj.optString("url", "")
                val group = obj.optString("group_title", fallbackGenre)
                if (name.isNotBlank()) {
                    list.add(
                        MediaItem(
                            id = if (isSeries) "alb_ser_$id" else "alb_mov_$id",
                            title = name,
                            posterUrl = logo,
                            backdropUrl = logo,
                            type = if (isSeries) ContentType.SERIES else ContentType.MOVIE,
                            year = "2026",
                            rating = "8.5",
                            genre = group,
                            description = "مشاهدة مباشرة عبر TOTTI TV",
                            duration = if (isSeries) "45 دقيقة" else "120 دقيقة",
                            streamUrl = url,
                            isTop = i < 10,
                            topRank = String.format("%02d", i + 1),
                            isFavorite = false
                        )
                    )
                }
            }
            list
        } catch (e: Exception) {
            Log.e("AlbashaApiClient", "parseMedia error: ${e.message}")
            emptyList()
        }
    }
}

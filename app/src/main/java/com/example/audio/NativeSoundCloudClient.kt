package com.example.audio

import com.example.model.SongItem
import com.example.model.TextFormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SoundCloudTranscoding(
    val url: String,
    val protocol: String, // "progressive" or "hls"
    val preset: String = ""
)

data class ResolvedSoundCloudPlaylist(
    val songs: List<SongItem>,
    val transcodingsById: Map<String, List<SoundCloudTranscoding>>,
    val clientId: String
)

class NativeSoundCloudClient {
    companion object {
        private const val PLAYLIST_PAGE_URL =
            "https://soundcloud.com/1chai65/sets/tet-nhac"
        private const val USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
        private val SCRIPT_SRC_REGEX =
            Regex("""<script[^>]+src="(https://a-v2\.sndcdn\.com/assets/[^"]+\.js)"""")
        private val CLIENT_ID_REGEX =
            Regex("""client_id\s*[:=]\s*["']([a-zA-Z0-9_-]{20,40})["']""")
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchPlaylist(): ResolvedSoundCloudPlaylist? = withContext(Dispatchers.IO) {
        val html = fetchText(PLAYLIST_PAGE_URL) ?: return@withContext null
        val clientId = extractClientId(html) ?: return@withContext null
        val hydrationJson = extractHydrationArray(html)

        var playlistObj: JSONObject? = null
        if (hydrationJson != null) {
            for (i in 0 until hydrationJson.length()) {
                val item = hydrationJson.optJSONObject(i) ?: continue
                if (item.optString("hydratable") == "playlist") {
                    playlistObj = item.optJSONObject("data")
                    break
                }
            }
        }
        if (playlistObj == null) {
            val resolveUrl =
                "https://api-v2.soundcloud.com/resolve?url=$PLAYLIST_PAGE_URL&client_id=$clientId"
            val resolvedJson = fetchText(resolveUrl)
            if (!resolvedJson.isNullOrBlank()) {
                playlistObj = runCatching { JSONObject(resolvedJson) }.getOrNull()
            }
        }
        val tracksArr = playlistObj?.optJSONArray("tracks") ?: return@withContext null
        if (tracksArr.length() == 0) return@withContext null

        val orderedIds = mutableListOf<Long>()
        val hydratedById = mutableMapOf<Long, JSONObject>()
        val missingIds = mutableListOf<Long>()

        for (i in 0 until tracksArr.length()) {
            val t = tracksArr.optJSONObject(i) ?: continue
            val id = t.optLong("id", 0L)
            if (id <= 0L) continue
            orderedIds.add(id)
            if (t.has("title") && t.optString("title").isNotBlank() && t.has("media")) {
                hydratedById[id] = t
            } else {
                missingIds.add(id)
            }
        }

        // Batch hydrate remaining stub tracks via api-v2
        missingIds.chunked(40).forEach { chunk ->
            val idsParam = chunk.joinToString(",")
            val apiUrl = "https://api-v2.soundcloud.com/tracks?ids=$idsParam&client_id=$clientId"
            val body = fetchText(apiUrl)
            if (!body.isNullOrBlank()) {
                runCatching {
                    val arr = JSONArray(body)
                    for (j in 0 until arr.length()) {
                        val obj = arr.optJSONObject(j) ?: continue
                        val id = obj.optLong("id", 0L)
                        if (id > 0L) hydratedById[id] = obj
                    }
                }
            }
        }

        val songs = mutableListOf<SongItem>()
        val transcodingsMap = mutableMapOf<String, List<SoundCloudTranscoding>>()

        orderedIds.forEachIndexed { idx, trackId ->
            val obj = hydratedById[trackId] ?: return@forEachIndexed
            val rawTitle = obj.optString("title", "Bài hát ${idx + 1}")
            val artist = obj.optJSONObject("user")?.optString("username", "").orEmpty()
            val durationMs = obj.optLong("duration", 0L)
            val songId = "sc_$trackId"

            val transcodings = mutableListOf<SoundCloudTranscoding>()
            val transArr = obj.optJSONObject("media")?.optJSONArray("transcodings")
            if (transArr != null) {
                for (k in 0 until transArr.length()) {
                    val tc = transArr.optJSONObject(k) ?: continue
                    val tcUrl = tc.optString("url", "")
                    val preset = tc.optString("preset", "")
                    val protocol = tc.optJSONObject("format")?.optString("protocol", "").orEmpty()
                    if (tcUrl.isNotBlank() && (protocol == "progressive" || protocol == "hls")) {
                        transcodings.add(SoundCloudTranscoding(url = tcUrl, protocol = protocol, preset = preset))
                    }
                }
            }

            if (transcodings.isNotEmpty()) {
                transcodingsMap[songId] = transcodings.sortedWith(
                    compareBy<SoundCloudTranscoding>(
                        { if (it.protocol == "progressive") 0 else 1 },
                        { if (it.preset.startsWith("abr")) 1 else 0 }
                    )
                )
                songs.add(
                    SongItem(
                        id = songId,
                        title = TextFormatUtils.cleanSongTitle(rawTitle),
                        fullTitle = rawTitle,
                        artist = artist,
                        duration = TextFormatUtils.formatMs(durationMs),
                        durationMs = durationMs,
                        isSoundCloud = true,
                        scIndex = songs.size,
                        isLoadedMeta = true
                    )
                )
            }
        }

        if (songs.isEmpty()) return@withContext null
        ResolvedSoundCloudPlaylist(
            songs = songs,
            transcodingsById = transcodingsMap,
            clientId = clientId
        )
    }

    suspend fun resolveStreamUrl(
        transcodings: List<SoundCloudTranscoding>,
        clientId: String
    ): String? = withContext(Dispatchers.IO) {
        for (tc in transcodings) {
            val sep = if ('?' in tc.url) "&" else "?"
            val endpoint = "${tc.url}${sep}client_id=$clientId"
            val raw = fetchText(endpoint) ?: continue
            val resolved = runCatching { JSONObject(raw).optString("url", "") }.getOrNull()
            if (!resolved.isNullOrBlank()) return@withContext resolved
        }
        null
    }

    private fun extractClientId(html: String): String? {
        val scriptUrls = SCRIPT_SRC_REGEX.findAll(html).map { it.groupValues[1] }.toList()
        for (url in scriptUrls.asReversed()) {
            val js = fetchText(url) ?: continue
            val match = CLIENT_ID_REGEX.find(js)
            if (match != null) return match.groupValues[1]
        }
        return null
    }

    private fun extractHydrationArray(html: String): JSONArray? {
        val marker = "window.__sc_hydration = "
        val start = html.indexOf(marker)
        if (start < 0) return null
        val jsonStart = html.indexOf('[', start + marker.length)
        if (jsonStart < 0) return null
        val endScript = html.indexOf("</script>", jsonStart)
        if (endScript < 0) return null
        val rawSlice = html.substring(jsonStart, endScript).trim().removeSuffix(";")
        return runCatching { JSONArray(rawSlice) }.getOrNull()
    }

    private fun fetchText(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Referer", "https://soundcloud.com/")
            .header("Accept", "*/*")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.string()
        }
    }.getOrNull()
}

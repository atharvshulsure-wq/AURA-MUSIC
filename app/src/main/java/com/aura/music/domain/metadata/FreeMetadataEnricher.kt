package com.aura.music.domain.metadata

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class EnrichedTrackMetadata(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val artworkUrl: String?,
    val previewAudioUrl: String?,
    val externalStoreUrl: String?,
    val providerName: String
)

/**
 * Cleans messy/jumbled filenames and titles (stripping resolutions like 1080p/320kbps, brackets,
 * and download tags) before querying the free public iTunes Search API, and fetches open lyrics
 * via the free public LRCLIB catalog (https://lrclib.net).
 */
class FreeMetadataEnricher {

    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        fun cleanJumbledQuery(rawQuery: String): String {
            return rawQuery
                .replace(Regex("\\.(mp3|m4a|flac|wav|ogg|aac|opus)$", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\[[^\\]]*\\]|\\([^)]*\\)"), " ")
                .replace(Regex("\\b(320kbps|192kbps|128kbps|1080p|720p|480p|4k|hd|uhd|hq)\b", RegexOption.IGNORE_CASE), " ")
                .replace(
                    Regex(
                        "\\b(official|video|audio|lyrics|lyrical|full|song|music|new|punjabi|hindi|vidmate|y2mate|snaptube|download|mp3|m4a|ft|feat)\\b",
                        RegexOption.IGNORE_CASE
                    ),
                    " "
                )
                .replace(Regex("[_|\\-]+"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }

    suspend fun lookupTrackMetadata(rawQuery: String): EnrichedTrackMetadata? = withContext(Dispatchers.IO) {
        val cleaned = cleanJumbledQuery(rawQuery)
        if (cleaned.length < 2) return@withContext null

        runCatching {
            val encoded = URLEncoder.encode(cleaned, "UTF-8")
            val endpoint = URL("https://itunes.apple.com/search?term=$encoded&media=music&entity=song&limit=1")
            val conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("Accept", "application/json")
            }

            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = json.parseToJsonElement(body).jsonObject
            val results = root["results"]?.jsonArray ?: return@withContext null
            if (results.isEmpty()) return@withContext null

            val first = results.first().jsonObject
            val trackName = first["trackName"]?.jsonPrimitive?.content ?: return@withContext null
            val artistName = first["artistName"]?.jsonPrimitive?.content ?: return@withContext null
            val genreName = first["primaryGenreName"]?.jsonPrimitive?.content ?: "Music"
            val art100 = first["artworkUrl100"]?.jsonPrimitive?.content
            val hiResArt = art100?.replace("100x100bb", "600x600bb")
            val previewUrl = first["previewUrl"]?.jsonPrimitive?.content
            val viewUrl = first["trackViewUrl"]?.jsonPrimitive?.content

            EnrichedTrackMetadata(
                title = trackName,
                artist = artistName,
                album = artistName, // Group under Artist Name per user preference
                genre = genreName,
                artworkUrl = hiResArt,
                previewAudioUrl = previewUrl,
                externalStoreUrl = viewUrl,
                providerName = "iTunes Public Catalog"
            )
        }.getOrNull()
    }

    /**
     * Fetches plain or synced lyrics from the free, open-source LRCLIB API (no key required).
     */
    suspend fun fetchPublicLyrics(title: String, artist: String): String? = withContext(Dispatchers.IO) {
        val cleanTitle = cleanJumbledQuery(title)
        val cleanArtist = cleanJumbledQuery(artist)
        if (cleanTitle.isBlank()) return@withContext null

        runCatching {
            val qTrack = URLEncoder.encode(cleanTitle, "UTF-8")
            val qArtist = URLEncoder.encode(cleanArtist, "UTF-8")
            val url = URL("https://lrclib.net/api/get?track_name=$qTrack&artist_name=$qArtist")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6000
                readTimeout = 6000
                setRequestProperty("User-Agent", "AURA-Android/1.0")
            }
            if (conn.responseCode != 200) return@withContext null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val obj = json.parseToJsonElement(body).jsonObject
            val plain = obj["plainLyrics"]?.jsonPrimitive?.content
            val synced = obj["syncedLyrics"]?.jsonPrimitive?.content
            synced?.takeIf { it.isNotBlank() } ?: plain?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}

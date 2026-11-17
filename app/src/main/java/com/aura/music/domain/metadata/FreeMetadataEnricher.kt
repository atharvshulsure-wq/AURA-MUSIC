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
 * Uses the free, public, zero-key Apple iTunes Search API to enrich missing metadata
 * or fetch official 30-second AAC preview URLs and high-res album artwork.
 * Never invents missing metadata if no match is found.
 */
class FreeMetadataEnricher {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun lookupTrackMetadata(rawQuery: String): EnrichedTrackMetadata? = withContext(Dispatchers.IO) {
        val cleaned = rawQuery
            .replace(Regex("\\.(mp3|m4a|flac|wav|ogg|aac)$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(official|video|audio|lyrics|hd|4k|vidmate|download)\\b", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("[_\\-]+"), " ")
            .trim()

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
            val collectionName = first["collectionName"]?.jsonPrimitive?.content ?: "Single"
            val genreName = first["primaryGenreName"]?.jsonPrimitive?.content ?: "Music"
            val art100 = first["artworkUrl100"]?.jsonPrimitive?.content
            val hiResArt = art100?.replace("100x100bb", "600x600bb")
            val previewUrl = first["previewUrl"]?.jsonPrimitive?.content
            val viewUrl = first["trackViewUrl"]?.jsonPrimitive?.content

            EnrichedTrackMetadata(
                title = trackName,
                artist = artistName,
                album = collectionName,
                genre = genreName,
                artworkUrl = hiResArt,
                previewAudioUrl = previewUrl,
                externalStoreUrl = viewUrl,
                providerName = "iTunes Public Catalog"
            )
        }.getOrNull()
    }
}

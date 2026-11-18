package com.aura.music.domain.spotify

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.PlaylistEntryEntity
import com.aura.music.data.preferences.SecureTokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom

@Serializable
data class ImportedSpotifyTrack(
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val spotifyUrl: String? = null
)

@Serializable
data class ImportedSpotifyPlaylist(
    val name: String,
    val description: String = "Imported into AURA",
    val spotifyPlaylistId: String? = null,
    val externalUrl: String? = null,
    val tracks: List<ImportedSpotifyTrack>
)

/**
 * Implements Official Spotify OAuth 2.0 PKCE authentication (zero client secret embedded in APK)
 * + Web API playlist metadata import + CSV/JSON offline fallback importers (Exportify / Spotify JSON format).
 * Automatically matches every imported track against the user's local library.
 */
class SpotifyImportManager(
    private val context: Context,
    private val tokenStore: SecureTokenStore
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        const val REDIRECT_URI = "aura://spotify-callback"
        const val AUTH_ENDPOINT = "https://accounts.spotify.com/authorize"
        const val TOKEN_ENDPOINT = "https://accounts.spotify.com/api/token"
    }

    /**
     * Builds an official OAuth 2.0 PKCE authorization URI using the user's configured Client ID.
     */
    fun buildPkceAuthorizationUri(clientId: String): Uri {
        tokenStore.spotifyClientId = clientId.trim()
        val verifierBytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val codeVerifier = Base64.encodeToString(
            verifierBytes,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        tokenStore.spotifyCodeVerifier = codeVerifier

        val digest = MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        val codeChallenge = Base64.encodeToString(
            digest,
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

        return Uri.parse(AUTH_ENDPOINT).buildUpon()
            .appendQueryParameter("client_id", clientId.trim())
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", codeChallenge)
            .appendQueryParameter("scope", "playlist-read-private playlist-read-collaborative")
            .build()
    }

    /**
     * Exchanges the OAuth authorization code for an access token via PKCE (no client secret required).
     */
    suspend fun exchangeCodeForToken(code: String): Boolean = withContext(Dispatchers.IO) {
        val clientId = tokenStore.spotifyClientId ?: return@withContext false
        val verifier = tokenStore.spotifyCodeVerifier ?: return@withContext false

        runCatching {
            val bodyParams = "client_id=$clientId&grant_type=authorization_code&code=$code" +
                "&redirect_uri=${Uri.encode(REDIRECT_URI)}&code_verifier=$verifier"

            val conn = (URL(TOKEN_ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            }
            conn.outputStream.use { it.write(bodyParams.toByteArray()) }
            if (conn.responseCode == 200) {
                val resp = conn.inputStream.bufferedReader().use { it.readText() }
                val root = json.parseToJsonElement(resp).jsonObject
                val token = root["access_token"]?.jsonPrimitive?.content
                if (!token.isNullOrBlank()) {
                    tokenStore.spotifyAccessToken = token
                    return@withContext true
                }
            }
            false
        }.getOrDefault(false)
    }

    /**
     * Fetches a public Spotify playlist directly from its share link (`open.spotify.com/playlist/...`)
     * without requiring OAuth login or a Developer Client ID.
     */
    suspend fun fetchPublicPlaylistFromEmbed(playlistUrlOrId: String): ImportedSpotifyPlaylist? =
        withContext(Dispatchers.IO) {
            val cleanId = playlistUrlOrId
                .substringAfterLast("/playlist/")
                .substringBefore("?")
                .trim()
            if (cleanId.isEmpty()) return@withContext null

            runCatching {
                val embedUrl = URL("https://open.spotify.com/embed/playlist/$cleanId")
                val conn = (embedUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 7000
                    readTimeout = 7000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14)")
                }
                if (conn.responseCode != 200) return@withContext null
                val html = conn.inputStream.bufferedReader().use { it.readText() }

                val scriptMatch = Regex("<script id=\"__NEXT_DATA__\"[^>]*>(.*?)</script>", RegexOption.DOT_MATCHES_ALL)
                    .find(html)?.groupValues?.getOrNull(1) ?: return@withContext null

                val root = json.parseToJsonElement(scriptMatch).jsonObject
                val entity = root["props"]?.jsonObject
                    ?.get("pageProps")?.jsonObject
                    ?.get("state")?.jsonObject
                    ?.get("data")?.jsonObject
                    ?.get("entity")?.jsonObject ?: return@withContext null

                val name = entity["name"]?.jsonPrimitive?.content ?: "Spotify Playlist"
                val trackList = entity["trackList"]?.jsonArray.orEmpty()
                val tracks = trackList.mapNotNull { el ->
                    val obj = el.jsonObject
                    val title = obj["title"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val subtitle = obj["subtitle"]?.jsonPrimitive?.content ?: "Unknown Artist"
                    val uriStr = obj["uri"]?.jsonPrimitive?.content
                    val trackUrl = if (uriStr != null && uriStr.startsWith("spotify:track:")) {
                        "https://open.spotify.com/track/${uriStr.removePrefix("spotify:track:")}"
                    } else null
                    ImportedSpotifyTrack(
                        title = title,
                        artist = subtitle,
                        album = subtitle,
                        spotifyUrl = trackUrl
                    )
                }

                if (tracks.isEmpty()) return@withContext null
                ImportedSpotifyPlaylist(
                    name = name,
                    description = "Imported via Spotify Link (${tracks.size} tracks)",
                    spotifyPlaylistId = cleanId,
                    externalUrl = "https://open.spotify.com/playlist/$cleanId",
                    tracks = tracks
                )
            }.getOrNull()
        }

    /**
     * Fetches a Spotify playlist's metadata using the active OAuth access token.
     */
    suspend fun fetchSpotifyPlaylistById(playlistIdOrUrl: String): ImportedSpotifyPlaylist? =
        withContext(Dispatchers.IO) {
            val token = tokenStore.spotifyAccessToken ?: return@withContext null
            val cleanId = playlistIdOrUrl
                .substringAfterLast("/playlist/")
                .substringBefore("?")
                .trim()
            if (cleanId.isEmpty()) return@withContext null

            runCatching {
                val conn = (URL("https://api.spotify.com/v1/playlists/$cleanId").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Authorization", "Bearer $token")
                }
                if (conn.responseCode != 200) return@withContext null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = json.parseToJsonElement(body).jsonObject

                val name = root["name"]?.jsonPrimitive?.content ?: "Spotify Playlist"
                val desc = root["description"]?.jsonPrimitive?.content ?: ""
                val extUrl = root["external_urls"]?.jsonObject?.get("spotify")?.jsonPrimitive?.content
                val items = root["tracks"]?.jsonObject?.get("items")?.jsonArray.orEmpty()

                val tracks = items.mapNotNull { itemEl ->
                    val trackObj = itemEl.jsonObject["track"]?.jsonObject ?: return@mapNotNull null
                    val title = trackObj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                    val artist = trackObj["artists"]?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("name")?.jsonPrimitive?.content ?: "Unknown Artist"
                    val albumObj = trackObj["album"]?.jsonObject
                    val album = albumObj?.get("name")?.jsonPrimitive?.content ?: "Single"
                    val art = albumObj?.get("images")?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("url")?.jsonPrimitive?.content
                    val dur = trackObj["duration_ms"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L
                    val trackUrl = trackObj["external_urls"]?.jsonObject?.get("spotify")?.jsonPrimitive?.content

                    ImportedSpotifyTrack(
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = dur,
                        artworkUrl = art,
                        spotifyUrl = trackUrl
                    )
                }

                ImportedSpotifyPlaylist(
                    name = name,
                    description = desc,
                    spotifyPlaylistId = cleanId,
                    externalUrl = extUrl ?: "https://open.spotify.com/playlist/$cleanId",
                    tracks = tracks
                )
            }.getOrNull()
        }

    /**
     * Parses CSV playlist exports (e.g. Exportify format: Track Name, Artist Name(s), Album Name, Duration (ms), Spotify URI/URL).
     */
    fun parseCsvPlaylist(playlistName: String, csvContent: String): ImportedSpotifyPlaylist {
        val lines = csvContent.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return ImportedSpotifyPlaylist(name = playlistName, tracks = emptyList())

        val headerCols = splitCsvLine(lines.first()).map { it.lowercase().trim() }
        val titleIdx = headerCols.indexOfFirst { it.contains("track name") || it == "title" || it == "name" }.coerceAtLeast(0)
        val artistIdx = headerCols.indexOfFirst { it.contains("artist") }.let { if (it >= 0) it else 1 }
        val albumIdx = headerCols.indexOfFirst { it.contains("album") }.let { if (it >= 0) it else 2 }
        val urlIdx = headerCols.indexOfFirst { it.contains("uri") || it.contains("url") || it.contains("spotify") }

        val dataLines = if (headerCols.any { it.contains("track") || it.contains("artist") || it.contains("title") }) {
            lines.drop(1)
        } else {
            lines
        }

        val tracks = dataLines.mapNotNull { line ->
            val cols = splitCsvLine(line)
            if (cols.size < 2) return@mapNotNull null
            val title = cols.getOrNull(titleIdx)?.trim().orEmpty()
            val artist = cols.getOrNull(artistIdx)?.trim().orEmpty().ifEmpty { "Unknown Artist" }
            val album = cols.getOrNull(albumIdx)?.trim().orEmpty().ifEmpty { "Single" }
            val rawUrl = if (urlIdx >= 0) cols.getOrNull(urlIdx)?.trim() else null
            val spotifyUrl = when {
                rawUrl == null -> "https://open.spotify.com/search/${Uri.encode("$title $artist")}"
                rawUrl.startsWith("spotify:track:") -> "https://open.spotify.com/track/${rawUrl.removePrefix("spotify:track:")}"
                else -> rawUrl
            }
            if (title.isEmpty()) null else ImportedSpotifyTrack(
                title = title,
                artist = artist,
                album = album,
                spotifyUrl = spotifyUrl
            )
        }

        return ImportedSpotifyPlaylist(
            name = playlistName,
            description = "Imported via CSV (${tracks.size} tracks)",
            tracks = tracks
        )
    }

    /**
     * Parses JSON playlist exports.
     */
    fun parseJsonPlaylist(playlistName: String, jsonContent: String): ImportedSpotifyPlaylist {
        return runCatching {
            json.decodeFromString<ImportedSpotifyPlaylist>(jsonContent)
        }.getOrElse {
            val arr = runCatching { json.parseToJsonElement(jsonContent).jsonArray }.getOrNull()
            val tracks = arr?.mapNotNull { el ->
                val obj = el.jsonObject
                val title = (obj["title"] ?: obj["trackName"] ?: obj["name"])?.jsonPrimitive?.content ?: return@mapNotNull null
                val artist = (obj["artist"] ?: obj["artistName"])?.jsonPrimitive?.content ?: "Unknown Artist"
                val album = (obj["album"] ?: obj["albumName"])?.jsonPrimitive?.content ?: "Single"
                val url = (obj["spotifyUrl"] ?: obj["externalUrl"])?.jsonPrimitive?.content
                    ?: "https://open.spotify.com/search/${Uri.encode("$title $artist")}"
                ImportedSpotifyTrack(title = title, artist = artist, album = album, spotifyUrl = url)
            }.orEmpty()
            ImportedSpotifyPlaylist(
                name = playlistName,
                description = "Imported via JSON (${tracks.size} tracks)",
                tracks = tracks
            )
        }
    }

    /**
     * Matches imported tracks against the local library:
     * - If a matching local file exists, links `localTrackId` so immediate local playback works.
     * - If not, marks `isAvailableLocally = false` and preserves `externalSourceUrl` for 1-tap acquisition.
     */
    fun matchWithLocalLibrary(
        playlistId: Long,
        importedTracks: List<ImportedSpotifyTrack>,
        localLibrary: List<LocalTrackEntity>
    ): List<PlaylistEntryEntity> {
        return importedTracks.mapIndexed { index, imported ->
            val match = localLibrary.firstOrNull { local ->
                local.title.equals(imported.title, ignoreCase = true) &&
                    (local.artist.contains(imported.artist, ignoreCase = true) ||
                        imported.artist.contains(local.artist, ignoreCase = true))
            }

            PlaylistEntryEntity(
                playlistId = playlistId,
                position = index,
                localTrackId = match?.id,
                title = imported.title,
                artist = imported.artist,
                album = imported.album,
                durationMs = match?.durationMs ?: imported.durationMs,
                artworkUri = match?.artworkUri ?: imported.artworkUrl,
                externalSourceUrl = imported.spotifyUrl
                    ?: "https://open.spotify.com/search/${Uri.encode("${imported.title} ${imported.artist}")}",
                isAvailableLocally = match != null
            )
        }
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(sb.toString())
                    sb.clear()
                }
                else -> sb.append(ch)
            }
        }
        result.add(sb.toString())
        return result
    }
}

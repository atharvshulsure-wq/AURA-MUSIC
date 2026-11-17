package com.aura.music.domain.instagram

import com.aura.music.domain.metadata.EnrichedTrackMetadata
import com.aura.music.domain.metadata.FreeMetadataEnricher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class SharedReelResolution(
    val sharedUrl: String,
    val identifiedTrack: EnrichedTrackMetadata?,
    val extractedHintText: String?,
    val requiresManualEntry: Boolean,
    val statusMessage: String
)

/**
 * Handles Instagram Reel & social audio URLs shared to AURA via Android's Share sheet (`ACTION_SEND`).
 *
 * Respects all API & privacy rules:
 * - Never scrapes private Instagram accounts or monitors personal likes.
 * - Inspects shared text or public OpenGraph page title hints when available, and enriches via iTunes public search.
 * - If Instagram hides Reel audio metadata behind login walls, honestly prompts the user for quick Title/Artist entry
 *   and never auto-adds shared discoveries to playlists or the main library.
 */
class InstagramReelAnalyzer(
    private val metadataEnricher: FreeMetadataEnricher
) {

    suspend fun resolveSharedTextOrUrl(sharedPayload: String): SharedReelResolution =
        withContext(Dispatchers.IO) {
            val urlRegex = Regex("(https?://[^\\s]+)")
            val extractedUrl = urlRegex.find(sharedPayload)?.value ?: sharedPayload.trim()

            // 1. Check if shared payload itself contains caption or audio hint alongside URL
            val textWithoutUrl = sharedPayload.replace(extractedUrl, "").trim()
            if (textWithoutUrl.length >= 4) {
                val match = metadataEnricher.lookupTrackMetadata(textWithoutUrl)
                if (match != null) {
                    return@withContext SharedReelResolution(
                        sharedUrl = extractedUrl,
                        identifiedTrack = match,
                        extractedHintText = textWithoutUrl,
                        requiresManualEntry = false,
                        statusMessage = "Identified '${match.title}' by ${match.artist} from shared caption."
                    )
                }
            }

            // 2. Attempt lightweight public OpenGraph <title> read (only works for public pages)
            val ogHint = fetchPublicOpenGraphTitle(extractedUrl)
            if (!ogHint.isNullOrBlank()) {
                val cleanedHint = ogHint
                    .replace("on Instagram", "", ignoreCase = true)
                    .replace("Instagram", "", ignoreCase = true)
                    .replace(Regex("[•|:\"']"), " ")
                    .trim()
                if (cleanedHint.length >= 4) {
                    val match = metadataEnricher.lookupTrackMetadata(cleanedHint)
                    if (match != null) {
                        return@withContext SharedReelResolution(
                            sharedUrl = extractedUrl,
                            identifiedTrack = match,
                            extractedHintText = cleanedHint,
                            requiresManualEntry = false,
                            statusMessage = "Identified '${match.title}' by ${match.artist} from public metadata."
                        )
                    }
                }
            }

            // 3. Honest fallback when Instagram restricts Reel audio metadata behind authentication
            SharedReelResolution(
                sharedUrl = extractedUrl,
                identifiedTrack = null,
                extractedHintText = ogHint,
                requiresManualEntry = true,
                statusMessage = "Instagram restricts direct Reel audio extraction without a Graph Business token. Enter the song or artist hint below to match and preview in AURA."
            )
        }

    private fun fetchPublicOpenGraphTitle(urlStr: String): String? {
        if (!urlStr.startsWith("http")) return null
        return runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android 14; Mobile)")
            }
            if (conn.responseCode != 200) return null
            val html = conn.inputStream.bufferedReader().use { it.readText().take(24_000) }
            val ogMatch = Regex("<meta\\s+property=\"og:title\"\\s+content=\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
            val titleMatch = Regex("<title>([^<]+)</title>", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
            ogMatch ?: titleMatch
        }.getOrNull()
    }
}

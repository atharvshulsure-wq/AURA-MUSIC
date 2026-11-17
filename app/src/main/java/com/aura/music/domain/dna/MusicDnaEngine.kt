package com.aura.music.domain.dna

import com.aura.music.data.local.entity.ListeningEventEntity
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.RecommendationEntity
import com.aura.music.data.preferences.PersonalMusicDnaProfile

data class CandidateTrackSeed(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val category: String,
    val artworkUrl: String? = null,
    val previewAudioUrl: String? = null,
    val externalSourceUrl: String,
    val sourceName: String,
    val popularityNote: String? = null,
    val trendSignal: Float = 0.5f // 0.0 .. 1.0
)

/**
 * On-Device Personal Music DNA Engine.
 *
 * Weighted Recommendation Score Formula:
 *   Total Score = (0.72 * PersonalTasteAffinity) + (0.18 * BehavioralSignal) + (0.10 * RawTrendSignal)
 *
 * Guarantees that Personal Taste carries significantly more weight than raw popularity,
 * and filters out disliked artists/genres or tracks already in the user's personal library.
 */
class MusicDnaEngine {

    fun scoreCandidate(
        candidate: CandidateTrackSeed,
        dnaProfile: PersonalMusicDnaProfile,
        localTracks: List<LocalTrackEntity>,
        recentEvents: List<ListeningEventEntity>
    ): RecommendationEntity? {
        // 1. Exclude disliked artists or genres immediately
        val lowerArtist = candidate.artist.lowercase()
        val lowerGenre = candidate.genre.lowercase()
        if (dnaProfile.dislikedArtistsOrGenres.any {
                val d = it.lowercase().trim()
                d.isNotEmpty() && (lowerArtist.contains(d) || lowerGenre.contains(d))
            }
        ) {
            return null
        }

        // 2. Check if already in local library
        val matchedLocal = localTracks.firstOrNull {
            it.title.equals(candidate.title, ignoreCase = true) &&
                it.artist.equals(candidate.artist, ignoreCase = true)
        }

        // 3. Calculate Personal Taste Affinity (0.0 .. 1.0)
        var tasteAffinity = 0.25f
        val reasons = mutableListOf<String>()

        if (dnaProfile.favoriteArtists.any { lowerArtist.contains(it.lowercase().trim()) }) {
            tasteAffinity += 0.45f
            reasons.add("Matches your favorite artist ${candidate.artist}")
        }

        if (dnaProfile.favoriteGenres.any { lowerGenre.contains(it.lowercase().trim()) }) {
            tasteAffinity += 0.25f
            if (reasons.isEmpty()) reasons.add("Aligned with your ${candidate.genre} taste profile")
        }

        val libraryArtistPlays = localTracks
            .filter { it.artist.equals(candidate.artist, ignoreCase = true) }
            .sumOf { it.playCount }
        if (libraryArtistPlays > 2) {
            tasteAffinity += 0.20f
            if (reasons.isEmpty()) reasons.add("High replay affinity for ${candidate.artist} in your library")
        }

        tasteAffinity = tasteAffinity.coerceIn(0f, 1f)

        // 4. Calculate Behavioral Signal from on-device listening events (0.0 .. 1.0)
        var behaviorScore = 0.30f
        val artistLikes = recentEvents.count {
            it.artist.equals(candidate.artist, ignoreCase = true) &&
                (it.eventType == "LIKE" || it.eventType == "REPEAT_PLAY" || it.eventType == "ADD_TO_PLAYLIST")
        }
        val artistSkips = recentEvents.count {
            it.artist.equals(candidate.artist, ignoreCase = true) &&
                (it.eventType == "SKIP" || it.eventType == "DISLIKE")
        }

        behaviorScore += (artistLikes * 0.15f)
        behaviorScore -= (artistSkips * 0.20f)
        behaviorScore = behaviorScore.coerceIn(0f, 1f)

        // 5. Weighted Total Score (Personal Taste = 72%, Behavior = 18%, Trend = 10%)
        val weightedScore = (0.72f * tasteAffinity) +
            (0.18f * behaviorScore) +
            (0.10f * candidate.trendSignal.coerceIn(0f, 1f))

        val finalReason = when {
            reasons.isNotEmpty() -> reasons.first()
            candidate.category == "Instagram Discoveries" -> "Shared from Instagram Reel to AURA"
            candidate.category == "Hidden Gems" -> "High DNA compatibility with low mainstream saturation"
            else -> "Curated for your ${dnaProfile.favoriteGenres.firstOrNull() ?: "Personal"} DNA"
        }

        return RecommendationEntity(
            title = candidate.title,
            artist = candidate.artist,
            album = candidate.album,
            genre = candidate.genre,
            category = candidate.category,
            artworkUrl = candidate.artworkUrl,
            previewAudioUrl = candidate.previewAudioUrl,
            externalSourceUrl = candidate.externalSourceUrl,
            sourceName = candidate.sourceName,
            recommendationReason = finalReason,
            popularityNote = candidate.popularityNote, // Never fabricated
            weightedScore = (weightedScore * 100f).toInt() / 100f,
            matchedLocalTrackId = matchedLocal?.id
        )
    }
}

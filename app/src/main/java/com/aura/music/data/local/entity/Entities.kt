package com.aura.music.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Represents a verified local audio track in the user's personal music library.
 * Recommendations NEVER enter this table without explicit user approval + local file existence.
 */
@Serializable
@Entity(
    tableName = "local_tracks",
    indices = [
        Index(value = ["contentUri"], unique = true),
        Index(value = ["title", "artist"]),
        Index(value = ["fileSize", "durationMs"])
    ]
)
data class LocalTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val mediaStoreId: Long? = null,
    val contentUri: String,
    val displayName: String,
    val relativePath: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String = "Unknown",
    val trackNumber: Int = 0,
    val durationMs: Long = 0L,
    val fileSize: Long = 0L,
    val mimeType: String = "audio/mpeg",
    val formatLabel: String = "MP3",
    val artworkUri: String? = null,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedTimestamp: Long = 0L,
    val dateAddedTimestamp: Long = System.currentTimeMillis(),
    val isPhysicallyOrganized: Boolean = false,
    val organizedPath: String? = null,
    val lyrics: String? = null,
    val fingerprintKey: String = ""
)

/**
 * Files with missing/uncertain metadata (e.g. "AUD-20261117-WA0001.mp3" or "VidMate_download_992.m4a")
 * are placed in Pending Identification until reviewed or enriched.
 */
@Serializable
@Entity(
    tableName = "pending_tracks",
    indices = [Index(value = ["contentUri"], unique = true)]
)
data class PendingTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contentUri: String,
    val filename: String,
    val currentFolder: String,
    val detectedTitle: String?,
    val detectedArtist: String?,
    val detectedAlbum: String?,
    val missingFieldsSummary: String, // e.g., "Missing Artist, Missing Album"
    val pendingCategory: String,      // "Missing Artist", "Missing Album", "Needs Review"
    val durationMs: Long = 0L,
    val fileSize: Long = 0L,
    val formatLabel: String = "MP3",
    val artworkUri: String? = null,
    val suggestedTitle: String? = null,
    val suggestedArtist: String? = null,
    val suggestedAlbum: String? = null,
    val dateDetected: Long = System.currentTimeMillis()
)

/**
 * Video files (MP4, MKV, WEBM) are strictly separated from the audio library.
 */
@Serializable
@Entity(
    tableName = "local_videos",
    indices = [Index(value = ["contentUri"], unique = true)]
)
data class VideoItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val contentUri: String,
    val filename: String,
    val title: String,
    val durationMs: Long,
    val fileSize: Long,
    val relativePath: String,
    val category: String, // "Music Videos" or "Other Videos"
    val thumbnailUri: String? = null,
    val dateAdded: Long = System.currentTimeMillis()
)

/**
 * Personal user playlists and imported Spotify playlist containers.
 */
@Serializable
@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val description: String = "",
    val coverUri: String? = null,
    val isSpotifyImport: Boolean = false,
    val spotifyPlaylistId: String? = null,
    val externalSpotifyUrl: String? = null,
    val isFavorite: Boolean = false,
    val lastPlayedTimestamp: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Cross-reference entry for tracks in a playlist.
 * Supports both locally matched tracks (`localTrackId != null`) and unavailable imported Spotify metadata.
 */
@Serializable
@Entity(
    tableName = "playlist_entries",
    indices = [Index(value = ["playlistId", "position"])]
)
data class PlaylistEntryEntity(
    @PrimaryKey(autoGenerate = true) val entryId: Long = 0L,
    val playlistId: Long,
    val position: Int,
    val localTrackId: Long? = null,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val externalSourceUrl: String? = null,
    val isAvailableLocally: Boolean = true
)

/**
 * Discover For Me & Shared Reel recommendations.
 * Never enters `local_tracks` unless the user acquires the track and approves it.
 */
@Serializable
@Entity(
    tableName = "discovery_recommendations",
    indices = [Index(value = ["title", "artist"], unique = true)]
)
data class RecommendationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val artist: String,
    val album: String = "",
    val genre: String = "",
    val category: String, // "For Your Taste", "Trending Now", "Similar Artists", "Emerging Artists", "Recently Popular", "Hidden Gems", "Instagram Discoveries"
    val artworkUrl: String? = null,
    val previewAudioUrl: String? = null, // Official 30s preview URL from iTunes/Deezer/Spotify when available, null otherwise
    val externalSourceUrl: String,
    val sourceName: String, // "Apple Music Chart", "iTunes Search API", "Instagram Reel Share", "Music DNA Engine"
    val recommendationReason: String,
    val popularityNote: String?, // Honest source metadata only (e.g., "Chart Rank #4 • Apple Music Top 100"), null if unknown
    val weightedScore: Float = 0f,
    val approvalState: String = "NONE", // "NONE", "LIKED", "DISLIKED", "SAVED_FOR_LATER"
    val matchedLocalTrackId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * On-device listening telemetry for Personal Music DNA learning.
 */
@Serializable
@Entity(tableName = "listening_events")
data class ListeningEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: Long?,
    val title: String,
    val artist: String,
    val genre: String,
    val eventType: String, // "PLAY", "COMPLETE", "REPEAT_PLAY", "SKIP", "LIKE", "DISLIKE", "ADD_TO_PLAYLIST"
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Audit log of physical file operations for safe rollback/undo.
 */
@Serializable
@Entity(tableName = "organization_logs")
data class OrganizationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val trackId: Long,
    val originalUri: String,
    val originalPath: String,
    val destinationUri: String,
    val destinationPath: String,
    val operationType: String, // "COPY_AND_VERIFY", "MOVE_AND_VERIFY"
    val verifiedChecksumOrSize: Long,
    val timestamp: Long = System.currentTimeMillis()
)

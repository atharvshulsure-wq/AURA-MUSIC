package com.aura.music.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.aura.music.data.local.entity.ListeningEventEntity
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.OrganizationLogEntity
import com.aura.music.data.local.entity.PendingTrackEntity
import com.aura.music.data.local.entity.PlaylistEntity
import com.aura.music.data.local.entity.PlaylistEntryEntity
import com.aura.music.data.local.entity.RecommendationEntity
import com.aura.music.data.local.entity.VideoItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AuraDao {

    // --- Local Audio Tracks ---
    @Query("SELECT * FROM local_tracks ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks ORDER BY title COLLATE NOCASE ASC")
    suspend fun getAllTracksOnce(): List<LocalTrackEntity>

    @Query("SELECT * FROM local_tracks WHERE lastPlayedTimestamp > 0 ORDER BY lastPlayedTimestamp DESC LIMIT 20")
    fun observeRecentlyPlayed(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks ORDER BY dateAddedTimestamp DESC LIMIT 25")
    fun observeRecentlyAdded(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks WHERE playCount > 0 ORDER BY playCount DESC LIMIT 25")
    fun observeMostPlayed(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks WHERE isFavorite = 1 ORDER BY title COLLATE NOCASE ASC")
    fun observeFavoriteTracks(): Flow<List<LocalTrackEntity>>

    @Query("SELECT * FROM local_tracks WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' OR album LIKE '%' || :query || '%'")
    suspend fun searchLocalTracks(query: String): List<LocalTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrack(track: LocalTrackEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<LocalTrackEntity>)

    @Update
    suspend fun updateTrack(track: LocalTrackEntity)

    @Query("UPDATE local_tracks SET isFavorite = :favorite WHERE id = :trackId")
    suspend fun setTrackFavorite(trackId: Long, favorite: Boolean)

    @Query("UPDATE local_tracks SET playCount = playCount + 1, lastPlayedTimestamp = :timestamp WHERE id = :trackId")
    suspend fun incrementPlayCount(trackId: Long, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE local_tracks SET skipCount = skipCount + 1 WHERE id = :trackId")
    suspend fun incrementSkipCount(trackId: Long)

    @Query("DELETE FROM local_tracks WHERE id = :trackId")
    suspend fun deleteTrackById(trackId: Long)

    // --- Pending Identification ---
    @Query("SELECT * FROM pending_tracks ORDER BY dateDetected DESC")
    fun observePendingTracks(): Flow<List<PendingTrackEntity>>

    @Query("SELECT * FROM pending_tracks ORDER BY dateDetected DESC")
    suspend fun getPendingTracksOnce(): List<PendingTrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingTrack(pending: PendingTrackEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingTracks(items: List<PendingTrackEntity>)

    @Delete
    suspend fun deletePendingTrack(pending: PendingTrackEntity)

    @Query("DELETE FROM pending_tracks WHERE id = :id")
    suspend fun deletePendingById(id: Long)

    // --- Separate Video Library ---
    @Query("SELECT * FROM local_videos ORDER BY dateAdded DESC")
    fun observeAllVideos(): Flow<List<VideoItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVideos(videos: List<VideoItemEntity>)

    // --- Playlists & Entries ---
    @Query("SELECT * FROM playlists ORDER BY isFavorite DESC, lastPlayedTimestamp DESC, createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlists")
    suspend fun getAllPlaylistsOnce(): List<PlaylistEntity>

    @Query("SELECT * FROM playlist_entries WHERE playlistId = :playlistId ORDER BY position ASC")
    fun observePlaylistEntries(playlistId: Long): Flow<List<PlaylistEntryEntity>>

    @Query("SELECT * FROM playlist_entries WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistEntriesOnce(playlistId: Long): List<PlaylistEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Update
    suspend fun updatePlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)

    @Query("DELETE FROM playlist_entries WHERE playlistId = :playlistId")
    suspend fun clearPlaylistEntries(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistEntry(entry: PlaylistEntryEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistEntries(entries: List<PlaylistEntryEntity>)

    @Query("DELETE FROM playlist_entries WHERE entryId = :entryId")
    suspend fun deletePlaylistEntry(entryId: Long)

    // --- Discovery & Recommendations ---
    @Query("SELECT * FROM discovery_recommendations WHERE approvalState != 'DISLIKED' ORDER BY weightedScore DESC, createdAt DESC")
    fun observeRecommendations(): Flow<List<RecommendationEntity>>

    @Query("SELECT * FROM discovery_recommendations")
    suspend fun getAllRecommendationsOnce(): List<RecommendationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecommendations(items: List<RecommendationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecommendation(item: RecommendationEntity): Long

    @Query("UPDATE discovery_recommendations SET approvalState = :state WHERE id = :id")
    suspend fun updateRecommendationState(id: Long, state: String)

    // --- Listening Events (Music DNA) ---
    @Query("SELECT * FROM listening_events ORDER BY timestamp DESC LIMIT 500")
    fun observeRecentListeningEvents(): Flow<List<ListeningEventEntity>>

    @Query("SELECT * FROM listening_events ORDER BY timestamp DESC LIMIT 500")
    suspend fun getRecentListeningEventsOnce(): List<ListeningEventEntity>

    @Insert
    suspend fun insertListeningEvent(event: ListeningEventEntity)

    // --- Physical Organization Audit Logs ---
    @Query("SELECT * FROM organization_logs ORDER BY timestamp DESC")
    fun observeOrganizationLogs(): Flow<List<OrganizationLogEntity>>

    @Insert
    suspend fun insertOrganizationLog(log: OrganizationLogEntity)

    @Delete
    suspend fun deleteOrganizationLog(log: OrganizationLogEntity)
}

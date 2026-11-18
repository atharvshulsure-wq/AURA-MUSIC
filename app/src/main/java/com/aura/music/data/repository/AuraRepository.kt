package com.aura.music.data.repository

import android.content.Context
import android.net.Uri
import com.aura.music.data.local.AuraDatabase
import com.aura.music.data.local.entity.ListeningEventEntity
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.PendingTrackEntity
import com.aura.music.data.local.entity.PlaylistEntity
import com.aura.music.data.local.entity.PlaylistEntryEntity
import com.aura.music.data.local.entity.RecommendationEntity
import com.aura.music.data.preferences.AuraPreferencesRepository
import com.aura.music.domain.dna.CandidateTrackSeed
import com.aura.music.domain.dna.MusicDnaEngine
import com.aura.music.domain.instagram.InstagramReelAnalyzer
import com.aura.music.domain.instagram.SharedReelResolution
import com.aura.music.domain.metadata.FreeMetadataEnricher
import com.aura.music.domain.organizer.PhysicalMusicOrganizer
import com.aura.music.domain.organizer.PhysicalOrganizationOutcome
import com.aura.music.domain.scanner.LocalMediaScanner
import com.aura.music.domain.scanner.MediaScanResult
import com.aura.music.domain.spotify.ImportedSpotifyPlaylist
import com.aura.music.domain.spotify.SpotifyImportManager
import com.aura.music.domain.trends.PublicTrendFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class AuraDatabaseBackupBundle(
    val exportedAtTimestamp: Long = System.currentTimeMillis(),
    val playlists: List<PlaylistEntity>,
    val playlistEntries: List<PlaylistEntryEntity>,
    val recommendations: List<RecommendationEntity>
)

class AuraRepository(
    private val context: Context,
    private val database: AuraDatabase,
    private val preferences: AuraPreferencesRepository,
    private val scanner: LocalMediaScanner,
    private val organizer: PhysicalMusicOrganizer,
    private val enricher: FreeMetadataEnricher,
    private val dnaEngine: MusicDnaEngine,
    private val trendFetcher: PublicTrendFetcher,
    private val spotifyManager: SpotifyImportManager,
    private val reelAnalyzer: InstagramReelAnalyzer
) {
    private val dao = database.auraDao()
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    val allTracksFlow = dao.observeAllTracks()
    val recentlyPlayedFlow = dao.observeRecentlyPlayed()
    val recentlyAddedFlow = dao.observeRecentlyAdded()
    val mostPlayedFlow = dao.observeMostPlayed()
    val favoriteTracksFlow = dao.observeFavoriteTracks()
    val pendingTracksFlow = dao.observePendingTracks()
    val videosFlow = dao.observeAllVideos()
    val playlistsFlow = dao.observePlaylists()
    val recommendationsFlow = dao.observeRecommendations()
    val listeningEventsFlow = dao.observeRecentListeningEvents()
    val organizationLogsFlow = dao.observeOrganizationLogs()

    fun observePlaylistEntries(playlistId: Long) = dao.observePlaylistEntries(playlistId)

    /**
     * Scans MediaStore + configured SAF folders (such as VidMate Downloads),
     * preserves existing play counts & favorite states, and optionally runs physical organization.
     */
    suspend fun scanAndSyncLocalMedia(): MediaScanResult = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val extraUris = listOfNotNull(
            settings.safRootTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() },
            settings.vidMateFolderTreeUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
        )

        val scanResult = scanner.scanAllAccessibleMedia(extraUris)
        val existingByUri = dao.getAllTracksOnce().associateBy { it.contentUri }

        val mergedTracks = scanResult.verifiedTracks.map { scanned ->
            val prev = existingByUri[scanned.contentUri]
            if (prev != null) {
                scanned.copy(
                    id = prev.id,
                    isFavorite = prev.isFavorite,
                    playCount = prev.playCount,
                    skipCount = prev.skipCount,
                    lastPlayedTimestamp = prev.lastPlayedTimestamp,
                    isPhysicallyOrganized = prev.isPhysicallyOrganized,
                    organizedPath = prev.organizedPath
                )
            } else {
                scanned
            }
        }

        dao.upsertTracks(mergedTracks)
        dao.upsertVideos(scanResult.separatedVideos)

        // Automatically identify & sort pending tracks online without manual user clicks
        val remainingPending = mutableListOf<PendingTrackEntity>()
        val autoPromotedTracks = mutableListOf<LocalTrackEntity>()

        for (pending in scanResult.pendingTracks) {
            val query = listOfNotNull(pending.detectedTitle, pending.detectedArtist)
                .joinToString(" ")
                .ifBlank { pending.filename }
            val enriched = enricher.lookupTrackMetadata(query)
            if (enriched != null) {
                val promoted = LocalTrackEntity(
                    contentUri = pending.contentUri,
                    displayName = pending.filename,
                    relativePath = pending.currentFolder,
                    title = enriched.title,
                    artist = enriched.artist,
                    album = enriched.artist,
                    genre = enriched.genre,
                    durationMs = pending.durationMs,
                    fileSize = pending.fileSize,
                    formatLabel = pending.formatLabel,
                    artworkUri = enriched.artworkUrl ?: pending.artworkUri,
                    fingerprintKey = LocalMediaScanner.buildFingerprintKey(
                        enriched.title, enriched.artist, pending.durationMs, pending.fileSize
                    )
                )
                val insertedId = dao.upsertTrack(promoted)
                autoPromotedTracks.add(promoted.copy(id = insertedId))
                dao.deletePendingById(pending.id)
            } else {
                remainingPending.add(pending)
            }
        }

        dao.upsertPendingTracks(remainingPending)

        // Automatically physically organize if SAF root is configured
        val safUriStr = settings.safRootTreeUri
        if (!safUriStr.isNullOrBlank() && settings.autoPhysicalOrganize) {
            val safUri = Uri.parse(safUriStr)
            organizer.ensureAuraDirectoryStructure(safUri)
            for (track in autoPromotedTracks) {
                val outcome = organizer.organizeVerifiedTrack(
                    track = track,
                    safRootTreeUri = safUri,
                    deleteOriginalAfterVerify = settings.deleteOriginalsAfterVerify
                )
                if (outcome.success) {
                    dao.updateTrack(
                        track.copy(
                            contentUri = outcome.destinationUri ?: track.contentUri,
                            isPhysicallyOrganized = true,
                            organizedPath = outcome.destinationRelativePath
                        )
                    )
                    outcome.auditLog?.let { dao.insertOrganizationLog(it) }
                }
            }
        }

        // Re-link any Spotify or Discovery items that now match local tracks
        relinkPlaylistsAndRecommendationsWithLocalLibrary()

        scanResult.copy(
            verifiedTracks = mergedTracks + autoPromotedTracks,
            pendingTracks = remainingPending
        )
    }

    /**
     * Refreshes personalized recommendations using on-device Music DNA + public trend sources.
     */
    suspend fun refreshRecommendationsAndTrends(): Int = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val localTracks = dao.getAllTracksOnce()
        val recentEvents = dao.getRecentListeningEventsOnce()

        val rawCandidates = if (settings.offlineMode) {
            trendFetcher.buildOfflineFallbackSeeds()
        } else {
            trendFetcher.fetchDiscoveryCandidates(settings.dnaProfile)
        }

        val existingStates = dao.getAllRecommendationsOnce()
            .associateBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }

        val scored = rawCandidates.mapNotNull { candidate ->
            dnaEngine.scoreCandidate(
                candidate = candidate,
                dnaProfile = settings.dnaProfile,
                localTracks = localTracks,
                recentEvents = recentEvents
            )?.let { rec ->
                val prev = existingStates["${rec.title.lowercase()}|${rec.artist.lowercase()}"]
                if (prev != null) {
                    rec.copy(id = prev.id, approvalState = prev.approvalState)
                } else {
                    rec
                }
            }
        }

        dao.upsertRecommendations(scored)
        preferences.updateLastSyncTimestamp()
        scored.size
    }

    /**
     * Confirms a Pending Identification item: updates its metadata, physically organizes it if SAF root is set,
     * adds it to `local_tracks`, and removes it from `pending_tracks`.
     */
    suspend fun confirmAndOrganizePendingTrack(
        pending: PendingTrackEntity,
        confirmedTitle: String,
        confirmedArtist: String,
        confirmedAlbum: String,
        confirmedArtworkUri: String?
    ): PhysicalOrganizationOutcome = withContext(Dispatchers.IO) {
        val newTrack = LocalTrackEntity(
            contentUri = pending.contentUri,
            displayName = pending.filename,
            relativePath = pending.currentFolder,
            title = confirmedTitle.trim().ifEmpty { pending.filename.substringBeforeLast('.') },
            artist = confirmedArtist.trim().ifEmpty { "Unknown Artist" },
            album = confirmedAlbum.trim().ifEmpty { "Singles" },
            durationMs = pending.durationMs,
            fileSize = pending.fileSize,
            formatLabel = pending.formatLabel,
            artworkUri = confirmedArtworkUri ?: pending.artworkUri,
            fingerprintKey = LocalMediaScanner.buildFingerprintKey(
                confirmedTitle,
                confirmedArtist,
                pending.durationMs,
                pending.fileSize
            )
        )

        val insertedId = dao.upsertTrack(newTrack)
        dao.deletePendingById(pending.id)

        val settings = preferences.settingsFlow.first()
        val safUriStr = settings.safRootTreeUri
        if (!safUriStr.isNullOrBlank()) {
            val outcome = organizer.organizeVerifiedTrack(
                track = newTrack.copy(id = insertedId),
                safRootTreeUri = Uri.parse(safUriStr),
                deleteOriginalAfterVerify = settings.deleteOriginalsAfterVerify
            )
            if (outcome.success) {
                dao.updateTrack(
                    newTrack.copy(
                        id = insertedId,
                        contentUri = outcome.destinationUri ?: newTrack.contentUri,
                        isPhysicallyOrganized = true,
                        organizedPath = outcome.destinationRelativePath
                    )
                )
                outcome.auditLog?.let { dao.insertOrganizationLog(it) }
            }
            return@withContext outcome
        }

        PhysicalOrganizationOutcome(
            success = true,
            destinationUri = newTrack.contentUri,
            destinationRelativePath = newTrack.relativePath,
            bytesVerified = newTrack.fileSize,
            originalRemoved = false,
            message = "Metadata saved and moved out of Pending into your Library. Select an AURA folder in Settings to physically move files on disk."
        )
    }

    /**
     * Enriches a Pending Track using the free iTunes public catalog API without inventing data.
     */
    suspend fun enrichPendingTrackFromWeb(pending: PendingTrackEntity): PendingTrackEntity? =
        withContext(Dispatchers.IO) {
            val query = listOfNotNull(pending.detectedTitle, pending.detectedArtist)
                .joinToString(" ")
                .ifBlank { pending.filename }
            val enriched = enricher.lookupTrackMetadata(query) ?: return@withContext null
            val updated = pending.copy(
                suggestedTitle = enriched.title,
                suggestedArtist = enriched.artist,
                suggestedAlbum = enriched.album,
                artworkUri = enriched.artworkUrl ?: pending.artworkUri
            )
            dao.upsertPendingTrack(updated)
            updated
        }

    /**
     * Organizes all verified tracks physically into `AURA/Music/<Artist>/<Album>/<Song.ext>`.
     */
    suspend fun organizeAllLibraryTracks(): Pair<Int, String> = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val safUriStr = settings.safRootTreeUri
            ?: return@withContext 0 to "Please select your AURA root folder via Storage Access Framework first."

        val safUri = Uri.parse(safUriStr)
        organizer.ensureAuraDirectoryStructure(safUri)

        val unorganized = dao.getAllTracksOnce().filter { !it.isPhysicallyOrganized }
        var successCount = 0
        for (track in unorganized) {
            val outcome = organizer.organizeVerifiedTrack(
                track = track,
                safRootTreeUri = safUri,
                deleteOriginalAfterVerify = settings.deleteOriginalsAfterVerify
            )
            if (outcome.success) {
                successCount++
                dao.updateTrack(
                    track.copy(
                        contentUri = outcome.destinationUri ?: track.contentUri,
                        isPhysicallyOrganized = true,
                        organizedPath = outcome.destinationRelativePath
                    )
                )
                outcome.auditLog?.let { dao.insertOrganizationLog(it) }
            }
        }
        successCount to "Physically organized $successCount track(s) into AURA/Music/<Artist>/<Album>/."
    }

    /**
     * Handles a shared Instagram Reel URL or manual song entry, adding it to Discovery Suggestions (never directly to library).
     */
    suspend fun handleSharedReelOrManualEntry(
        sharedUrl: String,
        manualTitle: String? = null,
        manualArtist: String? = null
    ): SharedReelResolution = withContext(Dispatchers.IO) {
        val settings = preferences.settingsFlow.first()
        val localTracks = dao.getAllTracksOnce()
        val events = dao.getRecentListeningEventsOnce()

        if (!manualTitle.isNullOrBlank()) {
            val query = "$manualTitle ${manualArtist.orEmpty()}".trim()
            val enriched = enricher.lookupTrackMetadata(query)
            val title = enriched?.title ?: manualTitle.trim()
            val artist = enriched?.artist ?: manualArtist?.trim().orEmpty().ifEmpty { "Unknown Artist" }
            val album = enriched?.album ?: "Instagram Reel Discovery"
            val seed = CandidateTrackSeed(
                title = title,
                artist = artist,
                album = album,
                genre = enriched?.genre ?: "Reel Discovery",
                category = "Instagram Discoveries",
                artworkUrl = enriched?.artworkUrl,
                previewAudioUrl = enriched?.previewAudioUrl,
                externalSourceUrl = sharedUrl.ifBlank {
                    enriched?.externalStoreUrl ?: "https://music.youtube.com/search?q=${Uri.encode("$title $artist")}"
                },
                sourceName = "Instagram Reel Share",
                popularityNote = if (enriched?.previewAudioUrl != null) "Official 30s Preview Available" else null,
                trendSignal = 0.80f
            )
            dnaEngine.scoreCandidate(seed, settings.dnaProfile, localTracks, events)?.let {
                dao.upsertRecommendation(it)
            }
            return@withContext SharedReelResolution(
                sharedUrl = sharedUrl,
                identifiedTrack = enriched,
                extractedHintText = query,
                requiresManualEntry = false,
                statusMessage = "Added '$title' by $artist to your Instagram Discoveries."
            )
        }

        val resolution = reelAnalyzer.resolveSharedTextOrUrl(sharedUrl)
        val matched = resolution.identifiedTrack
        if (matched != null) {
            val seed = CandidateTrackSeed(
                title = matched.title,
                artist = matched.artist,
                album = matched.album,
                genre = matched.genre,
                category = "Instagram Discoveries",
                artworkUrl = matched.artworkUrl,
                previewAudioUrl = matched.previewAudioUrl,
                externalSourceUrl = resolution.sharedUrl,
                sourceName = "Instagram Reel Share",
                popularityNote = if (matched.previewAudioUrl != null) "Official 30s Preview Available" else null,
                trendSignal = 0.85f
            )
            dnaEngine.scoreCandidate(seed, settings.dnaProfile, localTracks, events)?.let {
                dao.upsertRecommendation(it)
            }
        }
        resolution
    }

    /**
     * Imports a Spotify playlist (via OAuth API, CSV, or JSON) and matches tracks against local storage.
     */
    suspend fun saveImportedPlaylist(imported: ImportedSpotifyPlaylist): Long = withContext(Dispatchers.IO) {
        val localTracks = dao.getAllTracksOnce()
        val playlistId = dao.insertPlaylist(
            PlaylistEntity(
                name = imported.name,
                description = imported.description,
                isSpotifyImport = true,
                spotifyPlaylistId = imported.spotifyPlaylistId,
                externalSpotifyUrl = imported.externalUrl
            )
        )
        val entries = spotifyManager.matchWithLocalLibrary(playlistId, imported.tracks, localTracks)
        dao.insertPlaylistEntries(entries)
        playlistId
    }

    suspend fun createPersonalPlaylist(name: String, description: String): Long {
        return dao.insertPlaylist(
            PlaylistEntity(name = name.trim(), description = description.trim(), isSpotifyImport = false)
        )
    }

    suspend fun renamePlaylist(playlist: PlaylistEntity, newName: String) {
        dao.updatePlaylist(playlist.copy(name = newName.trim()))
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.clearPlaylistEntries(playlistId)
        dao.deletePlaylist(playlistId)
    }

    suspend fun addLocalTrackToPlaylist(playlistId: Long, track: LocalTrackEntity) {
        val existing = dao.getPlaylistEntriesOnce(playlistId)
        dao.insertPlaylistEntry(
            PlaylistEntryEntity(
                playlistId = playlistId,
                position = existing.size,
                localTrackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                artworkUri = track.artworkUri,
                externalSourceUrl = null,
                isAvailableLocally = true
            )
        )
        recordListeningEvent(track.id, track.title, track.artist, track.genre, "ADD_TO_PLAYLIST")
    }

    suspend fun removePlaylistEntry(entryId: Long) {
        dao.deletePlaylistEntry(entryId)
    }

    suspend fun reorderPlaylistEntries(playlistId: Long, reordered: List<PlaylistEntryEntity>) {
        val updated = reordered.mapIndexed { idx, item -> item.copy(position = idx) }
        dao.insertPlaylistEntries(updated)
    }

    suspend fun toggleTrackFavorite(track: LocalTrackEntity) {
        val newFav = !track.isFavorite
        dao.setTrackFavorite(track.id, newFav)
        if (newFav) {
            recordListeningEvent(track.id, track.title, track.artist, track.genre, "LIKE")
        }
    }

    suspend fun setRecommendationApproval(rec: RecommendationEntity, state: String) {
        dao.updateRecommendationState(rec.id, state)
        if (state == "LIKED" || state == "DISLIKED") {
            recordListeningEvent(null, rec.title, rec.artist, rec.genre, if (state == "LIKED") "LIKE" else "DISLIKE")
        }
    }

    suspend fun recordListeningEvent(
        trackId: Long?,
        title: String,
        artist: String,
        genre: String,
        eventType: String
    ) {
        dao.insertListeningEvent(
            ListeningEventEntity(
                trackId = trackId,
                title = title,
                artist = artist,
                genre = genre,
                eventType = eventType
            )
        )
        if (trackId != null && (eventType == "PLAY" || eventType == "REPEAT_PLAY")) {
            dao.incrementPlayCount(trackId)
        } else if (trackId != null && eventType == "SKIP") {
            dao.incrementSkipCount(trackId)
        }
    }

    suspend fun fetchAndCacheLyrics(track: LocalTrackEntity): String? = withContext(Dispatchers.IO) {
        if (!track.lyrics.isNullOrBlank()) return@withContext track.lyrics
        val fetched = enricher.fetchPublicLyrics(track.title, track.artist)
        if (!fetched.isNullOrBlank()) {
            dao.updateTrack(track.copy(lyrics = fetched))
        }
        fetched
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val playlists = dao.getAllPlaylistsOnce()
        val entries = playlists.flatMap { dao.getPlaylistEntriesOnce(it.id) }
        val recs = dao.getAllRecommendationsOnce()
        json.encodeToString(
            AuraDatabaseBackupBundle(
                playlists = playlists,
                playlistEntries = entries,
                recommendations = recs
            )
        )
    }

    suspend fun restoreBackupJson(rawJson: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val bundle = json.decodeFromString<AuraDatabaseBackupBundle>(rawJson)
            bundle.playlists.forEach { dao.insertPlaylist(it) }
            dao.insertPlaylistEntries(bundle.playlistEntries)
            dao.upsertRecommendations(bundle.recommendations)
            true
        }.getOrDefault(false)
    }

    private suspend fun relinkPlaylistsAndRecommendationsWithLocalLibrary() {
        val localTracks = dao.getAllTracksOnce()
        val playlists = dao.getAllPlaylistsOnce()
        for (pl in playlists) {
            val entries = dao.getPlaylistEntriesOnce(pl.id)
            val updated = entries.map { entry ->
                val match = localTracks.firstOrNull {
                    it.title.equals(entry.title, ignoreCase = true) &&
                        it.artist.equals(entry.artist, ignoreCase = true)
                }
                if (match != null) {
                    entry.copy(localTrackId = match.id, isAvailableLocally = true, artworkUri = match.artworkUri ?: entry.artworkUri)
                } else {
                    entry
                }
            }
            dao.insertPlaylistEntries(updated)
        }
    }
}

package com.aura.music.domain.scanner

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.PendingTrackEntity
import com.aura.music.data.local.entity.VideoItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class MediaScanResult(
    val verifiedTracks: List<LocalTrackEntity>,
    val pendingTracks: List<PendingTrackEntity>,
    val separatedVideos: List<VideoItemEntity>,
    val duplicateGroupsCount: Int
)

/**
 * Scans device audio via MediaStore + user-selected SAF folders (e.g., VidMate download directory).
 * Strictly separates video files (MP4/MKV/WEBM) from audio tracks (MP3/FLAC/WAV/M4A/AAC/OGG)
 * and routes files with missing/generic tags into Pending Identification.
 */
class LocalMediaScanner(private val context: Context) {

    companion object {
        val SUPPORTED_AUDIO_EXTENSIONS = setOf("mp3", "wav", "flac", "m4a", "aac", "ogg", "opus")
        val SUPPORTED_VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "mov", "avi")

        private val GENERIC_FILENAME_PATTERNS = listOf(
            Regex("^aud[-_]?\\d+", RegexOption.IGNORE_CASE),
            Regex("^track[-_ ]?\\d+", RegexOption.IGNORE_CASE),
            Regex("^unknown", RegexOption.IGNORE_CASE),
            Regex("^vidmate[-_]", RegexOption.IGNORE_CASE),
            Regex("^y2mate", RegexOption.IGNORE_CASE),
            Regex("^snapinsta", RegexOption.IGNORE_CASE),
            Regex("^audio[-_]?\\d+", RegexOption.IGNORE_CASE)
        )

        fun isUncertainMetadata(title: String?, artist: String?, album: String?, filename: String): Pair<Boolean, String> {
            val missing = mutableListOf<String>()
            val cleanTitle = title?.trim().orEmpty()
            val cleanArtist = artist?.trim().orEmpty()
            val cleanAlbum = album?.trim().orEmpty()

            if (cleanTitle.isEmpty() || GENERIC_FILENAME_PATTERNS.any { it.containsMatchIn(cleanTitle) }) {
                missing.add("Uncertain Title")
            }
            if (cleanArtist.isEmpty() || cleanArtist.equals("<unknown>", ignoreCase = true) ||
                cleanArtist.equals("Unknown Artist", ignoreCase = true)
            ) {
                missing.add("Missing Artist")
            }
            if (cleanAlbum.isEmpty() || cleanAlbum.equals("<unknown>", ignoreCase = true) ||
                cleanAlbum.equals("Unknown Album", ignoreCase = true)
            ) {
                missing.add("Missing Album")
            }
            if (GENERIC_FILENAME_PATTERNS.any { it.containsMatchIn(filename) } && missing.isEmpty()) {
                missing.add("Needs Review (Raw Download Name)")
            }
            return (missing.isNotEmpty()) to missing.joinToString(", ")
        }

        fun determinePendingCategory(missingSummary: String): String {
            return when {
                missingSummary.contains("Missing Artist") -> "Missing Artist"
                missingSummary.contains("Missing Album") -> "Missing Album"
                else -> "Needs Review"
            }
        }

        fun buildFingerprintKey(title: String, artist: String, durationMs: Long, fileSize: Long): String {
            val normTitle = title.lowercase().replace(Regex("[^a-z0-9]"), "")
            val normArtist = artist.lowercase().replace(Regex("[^a-z0-9]"), "")
            val durationBucket = durationMs / 2000L
            return "$normTitle|$normArtist|$durationBucket|${fileSize / 1024}"
        }
    }

    suspend fun scanAllAccessibleMedia(extraSafTreeUris: List<Uri> = emptyList()): MediaScanResult =
        withContext(Dispatchers.IO) {
            val verifiedTracks = mutableListOf<LocalTrackEntity>()
            val pendingTracks = mutableListOf<PendingTrackEntity>()
            val videos = mutableListOf<VideoItemEntity>()
            val seenUris = mutableSetOf<String>()

            // 1. Scan Android MediaStore.Audio
            val audioCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val audioProjection = arrayOf(
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.SIZE,
                MediaStore.Audio.Media.MIME_TYPE,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.DATE_ADDED,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA
            )

            val selection = "${MediaStore.Audio.Media.DURATION} >= 5000"
            runCatching {
                context.contentResolver.query(
                    audioCollection,
                    audioProjection,
                    selection,
                    null,
                    "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                    val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                    val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                    val pathCol = cursor.getColumnIndex(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA
                    )

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val displayName = cursor.getString(nameCol) ?: "Unknown.mp3"
                        val ext = displayName.substringAfterLast('.', "").lowercase()
                        val mime = cursor.getString(mimeCol) ?: "audio/mpeg"

                        // Never mix MP4 or video containers into the music library
                        if (ext in SUPPORTED_VIDEO_EXTENSIONS || mime.startsWith("video/")) {
                            continue
                        }

                        val contentUri = ContentUris.withAppendedId(audioCollection, id).toString()
                        seenUris.add(contentUri)

                        val rawTitle = cursor.getString(titleCol)
                        val rawArtist = cursor.getString(artistCol)
                        val rawAlbum = cursor.getString(albumCol)
                        val albumId = cursor.getLong(albumIdCol)
                        val durationMs = cursor.getLong(durationCol)
                        val size = cursor.getLong(sizeCol)
                        val trackNum = cursor.getInt(trackCol)
                        val relPath = if (pathCol >= 0) cursor.getString(pathCol) ?: "Music/" else "Music/"
                        val formatLabel = ext.uppercase().ifEmpty { "AUDIO" }
                        val artworkUri = ContentUris.withAppendedId(
                            Uri.parse("content://media/external/audio/albumart"),
                            albumId
                        ).toString()

                        val (isUncertain, missingSummary) = isUncertainMetadata(
                            title = rawTitle,
                            artist = rawArtist,
                            album = rawAlbum,
                            filename = displayName
                        )

                        if (isUncertain) {
                            pendingTracks.add(
                                PendingTrackEntity(
                                    contentUri = contentUri,
                                    filename = displayName,
                                    currentFolder = relPath,
                                    detectedTitle = rawTitle?.takeIf { it.isNotBlank() },
                                    detectedArtist = rawArtist?.takeIf { it != "<unknown>" },
                                    detectedAlbum = rawAlbum?.takeIf { it != "<unknown>" },
                                    missingFieldsSummary = missingSummary,
                                    pendingCategory = determinePendingCategory(missingSummary),
                                    durationMs = durationMs,
                                    fileSize = size,
                                    formatLabel = formatLabel,
                                    artworkUri = artworkUri
                                )
                            )
                        } else {
                            val cleanTitle = rawTitle!!.trim()
                            val cleanArtist = rawArtist!!.trim()
                            val cleanAlbum = rawAlbum!!.trim()
                            verifiedTracks.add(
                                LocalTrackEntity(
                                    mediaStoreId = id,
                                    contentUri = contentUri,
                                    displayName = displayName,
                                    relativePath = relPath,
                                    title = cleanTitle,
                                    artist = cleanArtist,
                                    album = cleanAlbum,
                                    trackNumber = trackNum,
                                    durationMs = durationMs,
                                    fileSize = size,
                                    mimeType = mime,
                                    formatLabel = formatLabel,
                                    artworkUri = artworkUri,
                                    isPhysicallyOrganized = relPath.contains("AURA/Music", ignoreCase = true),
                                    fingerprintKey = buildFingerprintKey(cleanTitle, cleanArtist, durationMs, size)
                                )
                            )
                        }
                    }
                }
            }

            // 2. Scan MediaStore.Video separately so videos never pollute the audio library
            val videoCollection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            }

            val videoProjection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Video.Media.RELATIVE_PATH else MediaStore.Video.Media.DATA
            )

            runCatching {
                context.contentResolver.query(
                    videoCollection,
                    videoProjection,
                    null,
                    null,
                    "${MediaStore.Video.Media.DATE_ADDED} DESC"
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                    val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                    val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                    val pathCol = cursor.getColumnIndex(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Video.Media.RELATIVE_PATH else MediaStore.Video.Media.DATA
                    )

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val name = cursor.getString(nameCol) ?: "Video.mp4"
                        val title = cursor.getString(titleCol) ?: name.substringBeforeLast('.')
                        val dur = cursor.getLong(durCol)
                        val size = cursor.getLong(sizeCol)
                        val path = if (pathCol >= 0) cursor.getString(pathCol) ?: "Movies/" else "Movies/"
                        val uriStr = ContentUris.withAppendedId(videoCollection, id).toString()

                        val isMusicVideo = path.contains("VidMate", ignoreCase = true) ||
                            path.contains("Music", ignoreCase = true) ||
                            name.contains("official video", ignoreCase = true) ||
                            name.contains("lyric", ignoreCase = true)

                        videos.add(
                            VideoItemEntity(
                                contentUri = uriStr,
                                filename = name,
                                title = title,
                                durationMs = dur,
                                fileSize = size,
                                relativePath = path,
                                category = if (isMusicVideo) "Music Videos" else "Other Videos",
                                thumbnailUri = uriStr
                            )
                        )
                    }
                }
            }

            // 3. Scan any user-selected SAF folders (e.g. VidMate Download directory)
            extraSafTreeUris.forEach { treeUri ->
                val rootDoc = DocumentFile.fromTreeUri(context, treeUri)
                if (rootDoc != null && rootDoc.exists()) {
                    scanSafDirectoryRecursive(
                        dir = rootDoc,
                        parentPath = rootDoc.name ?: "SelectedFolder",
                        seenUris = seenUris,
                        verifiedTracks = verifiedTracks,
                        pendingTracks = pendingTracks,
                        videos = videos
                    )
                }
            }

            val duplicateGroups = verifiedTracks
                .groupBy { "${it.title.lowercase().trim()}|${it.artist.lowercase().trim()}" }
                .count { it.value.size > 1 }

            MediaScanResult(
                verifiedTracks = verifiedTracks,
                pendingTracks = pendingTracks,
                separatedVideos = videos,
                duplicateGroupsCount = duplicateGroups
            )
        }

    private fun scanSafDirectoryRecursive(
        dir: DocumentFile,
        parentPath: String,
        seenUris: MutableSet<String>,
        verifiedTracks: MutableList<LocalTrackEntity>,
        pendingTracks: MutableList<PendingTrackEntity>,
        videos: MutableList<VideoItemEntity>
    ) {
        for (file in dir.listFiles()) {
            if (file.isDirectory) {
                scanSafDirectoryRecursive(
                    dir = file,
                    parentPath = "$parentPath/${file.name ?: "Folder"}",
                    seenUris = seenUris,
                    verifiedTracks = verifiedTracks,
                    pendingTracks = pendingTracks,
                    videos = videos
                )
            } else {
                val uriStr = file.uri.toString()
                if (uriStr in seenUris) continue
                val name = file.name ?: continue
                val ext = name.substringAfterLast('.', "").lowercase()

                if (ext in SUPPORTED_VIDEO_EXTENSIONS) {
                    seenUris.add(uriStr)
                    videos.add(
                        VideoItemEntity(
                            contentUri = uriStr,
                            filename = name,
                            title = name.substringBeforeLast('.'),
                            durationMs = 0L,
                            fileSize = file.length(),
                            relativePath = parentPath,
                            category = "Music Videos",
                            thumbnailUri = uriStr
                        )
                    )
                } else if (ext in SUPPORTED_AUDIO_EXTENSIONS) {
                    seenUris.add(uriStr)
                    val retriever = MediaMetadataRetriever()
                    var title: String? = null
                    var artist: String? = null
                    var album: String? = null
                    var durationMs = 0L
                    try {
                        retriever.setDataSource(context, file.uri)
                        title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                        artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                        album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                        durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    } catch (_: Exception) {
                    } finally {
                        runCatching { retriever.release() }
                    }

                    val (uncertain, missingSummary) = isUncertainMetadata(title, artist, album, name)
                    if (uncertain) {
                        pendingTracks.add(
                            PendingTrackEntity(
                                contentUri = uriStr,
                                filename = name,
                                currentFolder = parentPath,
                                detectedTitle = title,
                                detectedArtist = artist,
                                detectedAlbum = album,
                                missingFieldsSummary = missingSummary,
                                pendingCategory = determinePendingCategory(missingSummary),
                                durationMs = durationMs,
                                fileSize = file.length(),
                                formatLabel = ext.uppercase()
                            )
                        )
                    } else {
                        val cleanTitle = title!!.trim()
                        val cleanArtist = artist!!.trim()
                        val cleanAlbum = album!!.trim()
                        verifiedTracks.add(
                            LocalTrackEntity(
                                contentUri = uriStr,
                                displayName = name,
                                relativePath = parentPath,
                                title = cleanTitle,
                                artist = cleanArtist,
                                album = cleanAlbum,
                                durationMs = durationMs,
                                fileSize = file.length(),
                                formatLabel = ext.uppercase(),
                                fingerprintKey = buildFingerprintKey(cleanTitle, cleanArtist, durationMs, file.length())
                            )
                        )
                    }
                }
            }
        }
    }
}

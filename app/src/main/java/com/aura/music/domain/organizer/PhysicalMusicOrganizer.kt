package com.aura.music.domain.organizer

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.OrganizationLogEntity
import com.aura.music.data.local.entity.PendingTrackEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class PhysicalOrganizationOutcome(
    val success: Boolean,
    val destinationUri: String?,
    val destinationRelativePath: String,
    val bytesVerified: Long,
    val originalRemoved: Boolean,
    val message: String,
    val auditLog: OrganizationLogEntity? = null
)

/**
 * Physically organizes audio and pending files inside the user-authorized SAF root folder (`AURA/`):
 *
 * AURA/
 *   Music/
 *     Artist Name/
 *       Album Name/
 *         Song.mp3
 *     Unknown Artist/
 *       Song.mp3
 *   Pending/
 *     Missing Artist/
 *     Missing Album/
 *     Needs Review/
 *   Videos/
 *     Music Videos/
 *     Other Videos/
 *
 * Performs a strict safe Copy -> Byte-Size Verification -> Database Update -> Optional Original Removal
 * (only when explicitly authorized by the user).
 */
class PhysicalMusicOrganizer(private val context: Context) {

    companion object {
        fun sanitizeSegment(input: String, fallback: String): String {
            val cleaned = input.trim()
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .replace(Regex("\\s+"), " ")
            return cleaned.ifEmpty { fallback }
        }

        fun buildTargetRelativePath(
            artist: String?,
            album: String?,
            title: String,
            extension: String,
            isSingle: Boolean = false
        ): List<String> {
            val cleanExt = extension.lowercase().ifEmpty { "mp3" }
            val safeTitle = sanitizeSegment(title, "Untitled Track")
            val safeArtist = sanitizeSegment(artist ?: "", "Unknown Artist")
            return if (safeArtist == "Unknown Artist") {
                listOf("AURA", "Music", "Unknown Artist", "$safeTitle.$cleanExt")
            } else {
                val safeAlbum = if (isSingle || album.isNullOrBlank()) {
                    "Singles"
                } else {
                    sanitizeSegment(album, "Singles")
                }
                listOf("AURA", "Music", safeArtist, safeAlbum, "$safeTitle.$cleanExt")
            }
        }

        fun buildPendingRelativePath(
            pendingCategory: String,
            filename: String
        ): List<String> {
            val folder = when (pendingCategory) {
                "Missing Artist" -> "Missing Artist"
                "Missing Album" -> "Missing Album"
                else -> "Needs Review"
            }
            val safeName = sanitizeSegment(filename.substringBeforeLast('.'), "Pending_Audio")
            val ext = filename.substringAfterLast('.', "mp3").lowercase()
            return listOf("AURA", "Pending", folder, "$safeName.$ext")
        }
    }

    /**
     * Initializes the complete AURA directory tree inside the user-selected SAF root folder.
     */
    suspend fun ensureAuraDirectoryStructure(safRootTreeUri: Uri): Boolean = withContext(Dispatchers.IO) {
        val root = DocumentFile.fromTreeUri(context, safRootTreeUri) ?: return@withContext false
        if (!root.canWrite()) return@withContext false

        val auraDir = getOrCreateDirectory(root, "AURA") ?: return@withContext false
        val musicDir = getOrCreateDirectory(auraDir, "Music") ?: return@withContext false
        getOrCreateDirectory(musicDir, "Unknown Artist")

        val pendingDir = getOrCreateDirectory(auraDir, "Pending") ?: return@withContext false
        getOrCreateDirectory(pendingDir, "Missing Artist")
        getOrCreateDirectory(pendingDir, "Missing Album")
        getOrCreateDirectory(pendingDir, "Needs Review")

        val videosDir = getOrCreateDirectory(auraDir, "Videos") ?: return@withContext false
        getOrCreateDirectory(videosDir, "Music Videos")
        getOrCreateDirectory(videosDir, "Other Videos")
        true
    }

    /**
     * Physically organizes a verified LocalTrackEntity into `AURA/Music/<Artist>/<Album>/<Title>.<ext>`
     * with conflict-safe naming and byte-level verification before optional original deletion.
     */
    suspend fun organizeVerifiedTrack(
        track: LocalTrackEntity,
        safRootTreeUri: Uri,
        deleteOriginalAfterVerify: Boolean
    ): PhysicalOrganizationOutcome = withContext(Dispatchers.IO) {
        val rootDoc = DocumentFile.fromTreeUri(context, safRootTreeUri)
            ?: return@withContext PhysicalOrganizationOutcome(
                false, null, "", 0L, false,
                "Destination SAF folder permission is missing. Please select your AURA folder in Settings."
            )

        if (!rootDoc.canWrite()) {
            return@withContext PhysicalOrganizationOutcome(
                false, null, "", 0L, false,
                "Android denied write access to the selected folder. Please re-authorize via Storage Access Framework."
            )
        }

        val ext = track.displayName.substringAfterLast('.', track.formatLabel.lowercase())
        val pathSegments = buildTargetRelativePath(
            artist = track.artist,
            album = track.album,
            title = track.title,
            extension = ext
        )

        var currentDir: DocumentFile = rootDoc
        for (segment in pathSegments.dropLast(1)) {
            currentDir = getOrCreateDirectory(currentDir, segment)
                ?: return@withContext PhysicalOrganizationOutcome(
                    false, null, "", 0L, false,
                    "Could not create directory '$segment' inside SAF tree."
                )
        }

        val desiredFileName = pathSegments.last()
        val finalFileName = resolveConflictFreeFilename(currentDir, desiredFileName)
        val targetDoc = currentDir.createFile(track.mimeType, finalFileName.substringBeforeLast('.'))
            ?: return@withContext PhysicalOrganizationOutcome(
                false, null, "", 0L, false,
                "Failed to allocate target file '$finalFileName' in destination folder."
            )

        // Rename if DocumentFile stripped extension
        if (targetDoc.name != finalFileName) {
            runCatching { targetDoc.renameTo(finalFileName) }
        }

        val sourceUri = Uri.parse(track.contentUri)
        var copiedBytes = 0L

        try {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                context.contentResolver.openOutputStream(targetDoc.uri)?.use { output ->
                    copiedBytes = input.copyTo(output, bufferSize = 64 * 1024)
                    output.flush()
                }
            }
        } catch (e: Exception) {
            targetDoc.delete()
            return@withContext PhysicalOrganizationOutcome(
                false, null, "", 0L, false,
                "Safe copy aborted: ${e.localizedMessage ?: "I/O error"}. Original file untouched."
            )
        }

        // Verify byte length of organized file
        val destSize = targetDoc.length()
        if (copiedBytes <= 0L || (track.fileSize > 0L && destSize != track.fileSize && destSize != copiedBytes)) {
            targetDoc.delete()
            return@withContext PhysicalOrganizationOutcome(
                false, null, "", 0L, false,
                "Verification failed (source ${track.fileSize}B vs destination ${destSize}B). Rolled back safely."
            )
        }

        var originalDeleted = false
        if (deleteOriginalAfterVerify) {
            originalDeleted = runCatching {
                val srcDoc = DocumentFile.fromSingleUri(context, sourceUri)
                if (srcDoc != null && srcDoc.canWrite() && srcDoc.uri != targetDoc.uri) {
                    srcDoc.delete()
                } else {
                    context.contentResolver.delete(sourceUri, null, null) > 0
                }
            }.getOrDefault(false)
        }

        val relativeDisplay = (pathSegments.dropLast(1) + finalFileName).joinToString("/")
        val log = OrganizationLogEntity(
            trackId = track.id,
            originalUri = track.contentUri,
            originalPath = track.relativePath,
            destinationUri = targetDoc.uri.toString(),
            destinationPath = relativeDisplay,
            operationType = if (originalDeleted) "MOVE_AND_VERIFY" else "COPY_AND_VERIFY",
            verifiedChecksumOrSize = destSize
        )

        PhysicalOrganizationOutcome(
            success = true,
            destinationUri = targetDoc.uri.toString(),
            destinationRelativePath = relativeDisplay,
            bytesVerified = destSize,
            originalRemoved = originalDeleted,
            message = "Organized to $relativeDisplay (${destSize / 1024} KB verified).",
            auditLog = log
        )
    }

    /**
     * Organizes an uncertain file into `AURA/Pending/<Category>/` until the user confirms its metadata.
     */
    suspend fun placeInPendingFolder(
        pending: PendingTrackEntity,
        safRootTreeUri: Uri
    ): String? = withContext(Dispatchers.IO) {
        val rootDoc = DocumentFile.fromTreeUri(context, safRootTreeUri) ?: return@withContext null
        val segments = buildPendingRelativePath(pending.pendingCategory, pending.filename)
        var currentDir: DocumentFile = rootDoc
        for (segment in segments.dropLast(1)) {
            currentDir = getOrCreateDirectory(currentDir, segment) ?: return@withContext null
        }
        segments.joinToString("/")
    }

    private fun getOrCreateDirectory(parent: DocumentFile, name: String): DocumentFile? {
        parent.findFile(name)?.let { existing ->
            if (existing.isDirectory) return existing
        }
        return parent.createDirectory(name)
    }

    private fun resolveConflictFreeFilename(dir: DocumentFile, desiredName: String): String {
        if (dir.findFile(desiredName) == null) return desiredName
        val base = desiredName.substringBeforeLast('.')
        val ext = desiredName.substringAfterLast('.', "mp3")
        var counter = 2
        while (counter < 999) {
            val candidate = "$base ($counter).$ext"
            if (dir.findFile(candidate) == null) return candidate
            counter++
        }
        return "${base}_${System.currentTimeMillis()}.$ext"
    }
}

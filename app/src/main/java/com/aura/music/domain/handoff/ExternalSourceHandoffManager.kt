package com.aura.music.domain.handoff

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/**
 * Handles clean, honest external source handoff via standard Android Intents:
 * - Open in YouTube Music (`com.google.android.apps.youtube.music`)
 * - Open in Spotify (`com.spotify.music`)
 * - Get Song / Share to VidMate (`com.nemo.vidmate`) if installed and compatible, else Android Share Chooser
 * - Open Source URL in default browser
 *
 * Never reverse-engineers private APIs, never automates internal downloaders, and never claims a download
 * has completed until `LocalMediaScanner` / `NewMusicDetectionWorker` detects the actual file on storage.
 */
class ExternalSourceHandoffManager(private val context: Context) {

    companion object {
        const val PKG_YOUTUBE_MUSIC = "com.google.android.apps.youtube.music"
        const val PKG_SPOTIFY = "com.spotify.music"
        const val PKG_VIDMATE = "com.nemo.vidmate"
    }

    fun isAppInstalled(packageName: String): Boolean {
        return try {
            context.packageManager.getPackageInfo(packageName, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun openInYouTubeMusic(title: String, artist: String) {
        val query = Uri.encode("$title $artist")
        val ytmSearchUri = Uri.parse("https://music.youtube.com/search?q=$query")
        val intent = Intent(Intent.ACTION_VIEW, ytmSearchUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (isAppInstalled(PKG_YOUTUBE_MUSIC)) {
                setPackage(PKG_YOUTUBE_MUSIC)
            }
        }
        launchSafely(intent, ytmSearchUri)
    }

    fun openInSpotify(title: String, artist: String, explicitSpotifyUrl: String? = null) {
        val targetUri = if (!explicitSpotifyUrl.isNullOrBlank() && explicitSpotifyUrl.contains("spotify.com")) {
            Uri.parse(explicitSpotifyUrl)
        } else {
            Uri.parse("https://open.spotify.com/search/${Uri.encode("$title $artist")}")
        }
        val intent = Intent(Intent.ACTION_VIEW, targetUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (isAppInstalled(PKG_SPOTIFY)) {
                setPackage(PKG_SPOTIFY)
            }
        }
        launchSafely(intent, targetUri)
    }

    fun openOriginalSource(url: String) {
        val parsed = runCatching { Uri.parse(url) }.getOrNull() ?: return
        val intent = Intent(Intent.ACTION_VIEW, parsed).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    /**
     * Hands off a song query or source URL to VidMate if installed and able to accept standard `ACTION_SEND` / `ACTION_VIEW`,
     * or falls back to the native Android app chooser.
     */
    fun handoffGetSong(title: String, artist: String, sourceUrl: String): String {
        val sharePayload = if (sourceUrl.startsWith("http")) {
            sourceUrl
        } else {
            "https://www.youtube.com/results?search_query=${Uri.encode("$title $artist")}"
        }

        if (isAppInstalled(PKG_VIDMATE)) {
            val vidMateSendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, sharePayload)
                setPackage(PKG_VIDMATE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val resolved = context.packageManager.queryIntentActivities(vidMateSendIntent, 0)
            if (resolved.isNotEmpty()) {
                runCatching {
                    context.startActivity(vidMateSendIntent)
                    return "Handed off to VidMate. AURA will automatically detect the file once it appears in your downloads folder."
                }
            }
        }

        // Standard Android Share Chooser fallback
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "$title - $artist")
            putExtra(Intent.EXTRA_TEXT, sharePayload)
        }
        val chooser = Intent.createChooser(sendIntent, "Get '$title' via compatible app").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
        return "Opened external app chooser. Once downloaded, AURA will detect the file in your watched folders."
    }

    fun openVideoInExternalPlayer(videoContentUri: String) {
        val uri = runCatching { Uri.parse(videoContentUri) }.getOrNull() ?: return
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "video/*")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Play Video With").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    private fun launchSafely(preferredIntent: Intent, fallbackUri: Uri) {
        try {
            context.startActivity(preferredIntent)
        } catch (_: Exception) {
            val browserIntent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(browserIntent) }
        }
    }
}

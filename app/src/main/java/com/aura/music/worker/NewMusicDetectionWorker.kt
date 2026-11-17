package com.aura.music.worker

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.aura.music.AuraApplication
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/**
 * Monitors `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI` via WorkManager's ContentUriTrigger
 * so AURA detects newly downloaded audio files automatically without battery-draining polling.
 */
class NewMusicDetectionWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? AuraApplication ?: return Result.success()
        return try {
            app.repository.scanAndSyncLocalMedia()
            val settings = app.preferencesRepository.settingsFlow.first()
            if (settings.autoPhysicalOrganize && !settings.safRootTreeUri.isNullOrBlank()) {
                app.repository.organizeAllLibraryTracks()
            }
            // Re-arm ContentUri trigger for future downloads
            scheduleContentObserverWork(applicationContext)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "aura_new_music_uri_observer"

        fun scheduleContentObserverWork(context: Context) {
            val builder = Constraints.Builder()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                builder.addContentUriTrigger(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true)
                builder.setTriggerContentUpdateDelay(3, TimeUnit.SECONDS)
                builder.setTriggerContentMaxDelay(15, TimeUnit.SECONDS)
            }
            val request = OneTimeWorkRequestBuilder<NewMusicDetectionWorker>()
                .setConstraints(builder.build())
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}

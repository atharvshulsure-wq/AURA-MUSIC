package com.aura.music

import android.app.Application
import androidx.work.Configuration
import com.aura.music.data.local.AuraDatabase
import com.aura.music.data.preferences.AuraPreferencesRepository
import com.aura.music.data.preferences.SecureTokenStore
import com.aura.music.data.repository.AuraRepository
import com.aura.music.domain.dna.MusicDnaEngine
import com.aura.music.domain.handoff.ExternalSourceHandoffManager
import com.aura.music.domain.instagram.InstagramReelAnalyzer
import com.aura.music.domain.metadata.FreeMetadataEnricher
import com.aura.music.domain.organizer.PhysicalMusicOrganizer
import com.aura.music.domain.scanner.LocalMediaScanner
import com.aura.music.domain.spotify.SpotifyImportManager
import com.aura.music.domain.trends.PublicTrendFetcher
import com.aura.music.worker.NewMusicDetectionWorker
import com.aura.music.worker.TrendSyncWorker

class AuraApplication : Application(), Configuration.Provider {

    lateinit var database: AuraDatabase
        private set

    lateinit var preferencesRepository: AuraPreferencesRepository
        private set

    lateinit var secureTokenStore: SecureTokenStore
        private set

    lateinit var mediaScanner: LocalMediaScanner
        private set

    lateinit var physicalOrganizer: PhysicalMusicOrganizer
        private set

    lateinit var metadataEnricher: FreeMetadataEnricher
        private set

    lateinit var dnaEngine: MusicDnaEngine
        private set

    lateinit var trendFetcher: PublicTrendFetcher
        private set

    lateinit var spotifyImportManager: SpotifyImportManager
        private set

    lateinit var reelAnalyzer: InstagramReelAnalyzer
        private set

    lateinit var handoffManager: ExternalSourceHandoffManager
        private set

    lateinit var repository: AuraRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AuraDatabase.getInstance(this)
        preferencesRepository = AuraPreferencesRepository(this)
        secureTokenStore = SecureTokenStore(this)
        metadataEnricher = FreeMetadataEnricher()
        mediaScanner = LocalMediaScanner(this)
        physicalOrganizer = PhysicalMusicOrganizer(this)
        dnaEngine = MusicDnaEngine()
        trendFetcher = PublicTrendFetcher()
        spotifyImportManager = SpotifyImportManager(this, secureTokenStore)
        reelAnalyzer = InstagramReelAnalyzer(metadataEnricher)
        handoffManager = ExternalSourceHandoffManager(this)

        repository = AuraRepository(
            context = this,
            database = database,
            preferences = preferencesRepository,
            scanner = mediaScanner,
            organizer = physicalOrganizer,
            enricher = metadataEnricher,
            dnaEngine = dnaEngine,
            trendFetcher = trendFetcher,
            spotifyManager = spotifyImportManager,
            reelAnalyzer = reelAnalyzer
        )

        // Schedule background MediaStore ContentObserver & Periodic Trend Sync
        NewMusicDetectionWorker.scheduleContentObserverWork(this)
        TrendSyncWorker.schedulePeriodicSync(this, wifiOnly = false)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()
}

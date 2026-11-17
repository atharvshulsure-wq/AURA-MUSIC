package com.aura.music

import com.aura.music.data.local.entity.ListeningEventEntity
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.model.AuraPresetThemes
import com.aura.music.data.preferences.PersonalMusicDnaProfile
import com.aura.music.domain.dna.CandidateTrackSeed
import com.aura.music.domain.dna.MusicDnaEngine
import com.aura.music.domain.organizer.PhysicalMusicOrganizer
import com.aura.music.domain.scanner.LocalMediaScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuraDomainUnitTests {

    @Test
    fun testAll12RequiredThemePresetsExist() {
        val expectedNames = setOf(
            "Midnight Obsidian",
            "Ocean Blue",
            "Sage Serenity",
            "Lavender Haze",
            "Champagne Gold",
            "Arctic Frost",
            "Rose Quartz",
            "Sunset Amber",
            "Forest Emerald",
            "Deep Ocean",
            "Aurora Borealis",
            "Cloud White"
        )
        val actualNames = AuraPresetThemes.ALL_PRESETS.map { it.name }.toSet()
        assertEquals(12, AuraPresetThemes.ALL_PRESETS.size)
        assertEquals(expectedNames, actualNames)
    }

    @Test
    fun testPhysicalMusicOrganizerPathStructure() {
        val albumPath = PhysicalMusicOrganizer.buildTargetRelativePath(
            artist = "The Weeknd",
            album = "After Hours",
            title = "Blinding Lights",
            extension = "mp3"
        )
        assertEquals(
            listOf("AURA", "Music", "The Weeknd", "After Hours", "Blinding Lights.mp3"),
            albumPath
        )

        val unknownArtistPath = PhysicalMusicOrganizer.buildTargetRelativePath(
            artist = "",
            album = "",
            title = "Mystery Track",
            extension = "flac"
        )
        assertEquals(
            listOf("AURA", "Music", "Unknown Artist", "Mystery Track.flac"),
            unknownArtistPath
        )

        val pendingPath = PhysicalMusicOrganizer.buildPendingRelativePath(
            pendingCategory = "Missing Artist",
            filename = "AUD-20261117-WA0002.m4a"
        )
        assertEquals(
            listOf("AURA", "Pending", "Missing Artist", "AUD-20261117-WA0002.m4a"),
            pendingPath
        )
    }

    @Test
    fun testPendingIdentificationDetectionAndVideoSeparation() {
        val (uncertainRaw, summaryRaw) = LocalMediaScanner.isUncertainMetadata(
            title = "VIDMATE_download_8821",
            artist = "<unknown>",
            album = null,
            filename = "VIDMATE_download_8821.mp3"
        )
        assertTrue(uncertainRaw)
        assertTrue(summaryRaw.contains("Missing Artist"))

        val (uncertainClean, _) = LocalMediaScanner.isUncertainMetadata(
            title = "Veridis Quo",
            artist = "Daft Punk",
            album = "Discovery",
            filename = "09 - Veridis Quo.flac"
        )
        assertFalse(uncertainClean)

        assertTrue("mp4" in LocalMediaScanner.SUPPORTED_VIDEO_EXTENSIONS)
        assertFalse("mp4" in LocalMediaScanner.SUPPORTED_AUDIO_EXTENSIONS)
    }

    @Test
    fun testMusicDnaEnginePrioritizesPersonalTasteOverPopularityAndFiltersDisliked() {
        val engine = MusicDnaEngine()
        val profile = PersonalMusicDnaProfile(
            favoriteArtists = listOf("Daft Punk"),
            favoriteGenres = listOf("Electronic"),
            dislikedArtistsOrGenres = listOf("DislikedBand")
        )
        val localTracks = listOf(
            LocalTrackEntity(
                id = 1L,
                contentUri = "content://media/external/audio/media/1",
                displayName = "Something About Us.mp3",
                relativePath = "Music/",
                title = "Something About Us",
                artist = "Daft Punk",
                album = "Discovery",
                playCount = 12
            )
        )
        val events = listOf(
            ListeningEventEntity(
                trackId = 1L,
                title = "Something About Us",
                artist = "Daft Punk",
                genre = "Electronic",
                eventType = "LIKE"
            )
        )

        // Candidate 1: Matches personal taste (Daft Punk + Electronic), modest trend signal (0.3)
        val personalCandidate = CandidateTrackSeed(
            title = "Digital Love",
            artist = "Daft Punk",
            album = "Discovery",
            genre = "Electronic",
            category = "For Your Taste",
            externalSourceUrl = "https://open.spotify.com/track/123",
            sourceName = "Test",
            trendSignal = 0.3f
        )

        // Candidate 2: Unrelated artist/genre, maximum raw popularity trend signal (1.0)
        val mainstreamCandidate = CandidateTrackSeed(
            title = "Viral Chart Song",
            artist = "Random Pop Star",
            album = "Hits",
            genre = "Pop",
            category = "Trending Now",
            externalSourceUrl = "https://open.spotify.com/track/456",
            sourceName = "Test",
            trendSignal = 1.0f
        )

        // Candidate 3: Disliked artist -> must be rejected (null)
        val dislikedCandidate = CandidateTrackSeed(
            title = "No Thanks",
            artist = "DislikedBand",
            album = "None",
            genre = "Rock",
            category = "Trending Now",
            externalSourceUrl = "https://open.spotify.com/track/789",
            sourceName = "Test",
            trendSignal = 0.99f
        )

        val scoredPersonal = engine.scoreCandidate(personalCandidate, profile, localTracks, events)
        val scoredMainstream = engine.scoreCandidate(mainstreamCandidate, profile, localTracks, events)
        val scoredDisliked = engine.scoreCandidate(dislikedCandidate, profile, localTracks, events)

        assertNotNull(scoredPersonal)
        assertNotNull(scoredMainstream)
        assertNull(scoredDisliked)
        assertTrue(scoredPersonal!!.weightedScore > scoredMainstream!!.weightedScore)
    }
}

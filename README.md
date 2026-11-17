# AURA | Complete Native Android Music Ecosystem

**"My music, my taste, my library, my control."**

## Architecture & Module Inventory

- **Platform & Stack**: 100% Native Android (`minSdk = 26`, `targetSdk = 35`), Kotlin 2.0, Jetpack Compose, Material 3, AndroidX Media3 (`ExoPlayer` + `MediaLibraryService`), Room SQLite Database, Preferences DataStore, WorkManager, Storage Access Framework (`DocumentFile`), Android Keystore (`EncryptedSharedPreferences`), and Coil.
- **Visual Design**: Luxury Liquid-Glass UI with deep midnight canvas, animated ambient lighting orbs, frosted translucent cards, audio spectrum visualizer, persistent mini-player, and **AURA Studio** featuring all 12 built-in presets + live Home/Player/Playlist preview before applying.
- **Core Capabilities**:
  1. **Local Music Scanner (`LocalMediaScanner.kt`)**: Scans `MediaStore.Audio` + user-selected SAF folders (including your **VidMate Downloads** folder), supporting MP3, WAV, FLAC, M4A, AAC, OGG, and OPUS while isolating MP4/MKV/WEBM videos into the separate **Video Library**.
  2. **Physical Music Organization (`PhysicalMusicOrganizer.kt`)**: Physically organizes verified tracks into `AURA/Music/<Artist Name>/<Album Name>/<Song.ext>` (or `Unknown Artist/`), routes uncertain files into `AURA/Pending/<Missing Artist|Missing Album|Needs Review>/`, performs byte-size verification after copying, logs every move for rollback, and never deletes originals without explicit authorization.
  3. **Automatic New Music Detection (`NewMusicDetectionWorker.kt`)**: Uses WorkManager `ContentUriTrigger` on `MediaStore.Audio.Media.EXTERNAL_CONTENT_URI` for zero-polling background detection.
  4. **Personal Music DNA (`MusicDnaEngine.kt`)**: 100% on-device preference profile and event learner (`PLAY`, `REPEAT_PLAY`, `SKIP`, `LIKE`, `DISLIKE`, `ADD_TO_PLAYLIST`) with weighted scoring (`72% Personal Taste + 18% Behavior + 10% Trend Signal`).
  5. **Spotify Playlist Metadata Import (`SpotifyImportManager.kt`)**: Official OAuth 2.0 PKCE flow (`aura://spotify-callback`, zero embedded secrets) + CSV & JSON fallback importers with automatic local track matching.
  6. **Share to AURA & External Handoff (`InstagramReelAnalyzer.kt`, `ExternalSourceHandoffManager.kt`)**: Registers AURA in the Android Share sheet for Instagram Reels, identifies metadata via public OpenGraph/iTunes catalog with manual fallback, and offers 1-tap handoff to YouTube Music, Spotify, VidMate (if installed), or the Android app chooser.

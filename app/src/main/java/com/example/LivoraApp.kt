package com.example

import android.app.Application
import com.example.data.local.MediaStoreAudioSource
import com.example.data.local.PreferencesDataStore
import com.example.database.LivoraDatabase
import com.example.player.LivoraAudioEngine
import com.example.player.LivoraMediaCache
import com.example.player.LivoraPlayerManager
import com.example.repository.ArchiveAudioRepository
import com.example.repository.AudiusRepository
import com.example.repository.CatalogRepository
import com.example.repository.InnerTubeRepository
import com.example.repository.LyricsRepository
import com.example.repository.MusicRepository
import com.example.repository.OpenMusicRepository
import com.example.repository.PlaylistRepository
import com.example.repository.SettingsRepository

class LivoraApp : Application() {

    lateinit var database: LivoraDatabase
        private set

    lateinit var preferencesDataStore: PreferencesDataStore
        private set

    lateinit var mediaStoreAudioSource: MediaStoreAudioSource
        private set

    lateinit var musicRepository: MusicRepository
        private set

    lateinit var audiusRepository: AudiusRepository
        private set

    lateinit var archiveAudioRepository: ArchiveAudioRepository
        private set

    lateinit var catalogRepository: CatalogRepository
        private set

    lateinit var playlistRepository: PlaylistRepository
        private set

    lateinit var innerTubeRepository: InnerTubeRepository
        private set

    lateinit var openMusicRepository: OpenMusicRepository
        private set

    lateinit var lyricsRepository: LyricsRepository
        private set

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var audioEngine: LivoraAudioEngine
        private set

    lateinit var mediaCache: LivoraMediaCache
        private set

    lateinit var playerManager: LivoraPlayerManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = LivoraDatabase.getInstance(this)
        preferencesDataStore = PreferencesDataStore(this)
        mediaStoreAudioSource = MediaStoreAudioSource(this)

        musicRepository = MusicRepository(
            context = this,
            mediaStoreSource = mediaStoreAudioSource,
            favoriteDao = database.favoriteDao(),
            historyDao = database.historyDao(),
            importedTrackDao = database.importedTrackDao()
        )
        audiusRepository = AudiusRepository(musicRepository)
        archiveAudioRepository = ArchiveAudioRepository(musicRepository)
        catalogRepository = CatalogRepository(musicRepository)
        playlistRepository = PlaylistRepository(database.playlistDao())
        innerTubeRepository = InnerTubeRepository(database.historyDao(), preferencesDataStore)
        openMusicRepository = OpenMusicRepository(innerTubeRepository, musicRepository)
        lyricsRepository = LyricsRepository(this, database.lyricsDao(), preferencesDataStore)
        settingsRepository = SettingsRepository(preferencesDataStore)

        audioEngine = LivoraAudioEngine(preferencesDataStore)
        mediaCache = LivoraMediaCache(this)
        playerManager = LivoraPlayerManager(
            context = this,
            musicRepository = musicRepository,
            settingsRepository = settingsRepository,
            openMusicRepository = openMusicRepository
        )
    }
}

package com.example.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.database.dao.FavoriteDao
import com.example.database.dao.HistoryDao
import com.example.database.dao.ImportedTrackDao
import com.example.database.dao.LyricsDao
import com.example.database.dao.PlaylistDao
import com.example.database.entity.CustomLyricsEntity
import com.example.database.entity.FavoriteEntity
import com.example.database.entity.ImportedTrackEntity
import com.example.database.entity.PlayHistoryEntity
import com.example.database.entity.PlaylistEntity
import com.example.database.entity.PlaylistTrackEntity
import com.example.database.entity.SearchHistoryEntity

@Database(
    entities = [
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        FavoriteEntity::class,
        PlayHistoryEntity::class,
        SearchHistoryEntity::class,
        ImportedTrackEntity::class,
        CustomLyricsEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class LivoraDatabase : RoomDatabase() {
    abstract fun playlistDao(): PlaylistDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun historyDao(): HistoryDao
    abstract fun importedTrackDao(): ImportedTrackDao
    abstract fun lyricsDao(): LyricsDao

    companion object {
        @Volatile
        private var instance: LivoraDatabase? = null

        fun getInstance(context: Context): LivoraDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    LivoraDatabase::class.java,
                    "livora_music.db"
                ).build().also { instance = it }
            }
        }
    }
}

package com.aura.music.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.aura.music.data.local.dao.AuraDao
import com.aura.music.data.local.entity.ListeningEventEntity
import com.aura.music.data.local.entity.LocalTrackEntity
import com.aura.music.data.local.entity.OrganizationLogEntity
import com.aura.music.data.local.entity.PendingTrackEntity
import com.aura.music.data.local.entity.PlaylistEntity
import com.aura.music.data.local.entity.PlaylistEntryEntity
import com.aura.music.data.local.entity.RecommendationEntity
import com.aura.music.data.local.entity.VideoItemEntity

@Database(
    entities = [
        LocalTrackEntity::class,
        PendingTrackEntity::class,
        VideoItemEntity::class,
        PlaylistEntity::class,
        PlaylistEntryEntity::class,
        RecommendationEntity::class,
        ListeningEventEntity::class,
        OrganizationLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun auraDao(): AuraDao

    companion object {
        @Volatile
        private var INSTANCE: AuraDatabase? = null

        fun getInstance(context: Context): AuraDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AuraDatabase::class.java,
                    "aura_personal_music.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}

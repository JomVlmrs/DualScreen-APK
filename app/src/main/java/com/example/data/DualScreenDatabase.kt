package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SceneEntity::class,
        SourceEntity::class,
        AudioChannelEntity::class,
        RecordingEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class DualScreenDatabase : RoomDatabase() {
    abstract fun sceneDao(): SceneDao
    abstract fun sourceDao(): SourceDao
    abstract fun audioChannelDao(): AudioChannelDao
    abstract fun recordingDao(): RecordingDao

    companion object {
        @Volatile
        private var INSTANCE: DualScreenDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Remove old pre-seeded template scenes so installs start with empty OBS-style scenes
                // while preserving custom user scenes and recordings.
                db.execSQL("DELETE FROM scenes WHERE isBuiltIn = 1")
            }
        }

        fun getInstance(context: Context): DualScreenDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DualScreenDatabase::class.java,
                    "dualscreen_studio.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

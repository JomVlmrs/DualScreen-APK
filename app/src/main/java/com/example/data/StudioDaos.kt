package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SceneDao {
    @Query("SELECT * FROM scenes ORDER BY sortOrder ASC, id ASC")
    fun observeScenes(): Flow<List<SceneEntity>>

    @Query("SELECT COUNT(*) FROM scenes")
    suspend fun countScenes(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScene(scene: SceneEntity): Long

    @Update
    suspend fun updateScene(scene: SceneEntity)

    @Delete
    suspend fun deleteScene(scene: SceneEntity)

    @Query("SELECT * FROM scenes WHERE id = :id")
    suspend fun getSceneById(id: Long): SceneEntity?
}

@Dao
interface SourceDao {
    @Query("SELECT * FROM sources WHERE sceneId = :sceneId ORDER BY zOrder ASC, id ASC")
    fun observeSourcesForScene(sceneId: Long): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources ORDER BY sceneId ASC, zOrder ASC, id ASC")
    fun observeAllSources(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources WHERE sceneId = :sceneId ORDER BY zOrder ASC, id ASC")
    suspend fun getSourcesForScene(sceneId: Long): List<SourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSource(source: SourceEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSources(sources: List<SourceEntity>)

    @Update
    suspend fun updateSource(source: SourceEntity)

    @Delete
    suspend fun deleteSource(source: SourceEntity)
}

@Dao
interface AudioChannelDao {
    @Query("SELECT * FROM audio_channels ORDER BY sortOrder ASC, id ASC")
    fun observeChannels(): Flow<List<AudioChannelEntity>>

    @Query("SELECT COUNT(*) FROM audio_channels")
    suspend fun countChannels(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChannels(channels: List<AudioChannelEntity>)

    @Update
    suspend fun updateChannel(channel: AudioChannelEntity)
}

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun observeRecordings(): Flow<List<RecordingEntity>>

    @Query("SELECT * FROM recordings WHERE mediaUri = :uri LIMIT 1")
    suspend fun findByUri(uri: String): RecordingEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecording(recording: RecordingEntity): Long

    @Update
    suspend fun updateRecording(recording: RecordingEntity)

    @Delete
    suspend fun deleteRecording(recording: RecordingEntity)

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun deleteById(id: Long)
}

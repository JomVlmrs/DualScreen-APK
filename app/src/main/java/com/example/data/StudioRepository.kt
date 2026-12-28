package com.example.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.example.plugins.ImportedObsCollection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class StudioRepository(
    private val context: Context,
    private val database: DualScreenDatabase
) {
    private val sceneDao = database.sceneDao()
    private val sourceDao = database.sourceDao()
    private val audioDao = database.audioChannelDao()
    private val recordingDao = database.recordingDao()

    val scenes: Flow<List<SceneEntity>> = sceneDao.observeScenes()
    val allSources: Flow<List<SourceEntity>> = sourceDao.observeAllSources()
    val audioChannels: Flow<List<AudioChannelEntity>> = audioDao.observeChannels()
    val recordings: Flow<List<RecordingEntity>> = recordingDao.observeRecordings()

    fun sourcesForScene(sceneId: Long): Flow<List<SourceEntity>> =
        sourceDao.observeSourcesForScene(sceneId)

    suspend fun ensureDefaultMobileSceneIfNeeded(alreadySeeded: Boolean): Boolean = withContext(Dispatchers.IO) {
        if (!alreadySeeded && sceneDao.countScenes() == 0) {
            val sceneId = sceneDao.insertScene(
                SceneEntity(
                    name = "Mobile Screen",
                    subtitle = "Direct Screen Capture",
                    sortOrder = 0,
                    accentHex = "#22D3EE",
                    isBuiltIn = true
                )
            )
            sourceDao.insertSources(
                listOf(
                    SourceEntity(
                        sceneId = sceneId,
                        name = "Display Capture",
                        type = SourceType.DISPLAY.name,
                        zOrder = 0,
                        xFraction = 0f,
                        yFraction = 0f,
                        widthFraction = 1f,
                        heightFraction = 1f
                    )
                )
            )
            return@withContext true
        }
        false
    }

    suspend fun importObsCollection(collection: ImportedObsCollection): Long? = withContext(Dispatchers.IO) {
        val baseOrder = sceneDao.countScenes()
        var firstCreatedId: Long? = null
        collection.scenes.forEachIndexed { idx, imported ->
            val newSceneId = sceneDao.insertScene(
                imported.scene.copy(
                    id = 0L,
                    sortOrder = baseOrder + idx,
                    isBuiltIn = false
                )
            )
            if (firstCreatedId == null) firstCreatedId = newSceneId
            if (imported.sources.isNotEmpty()) {
                sourceDao.insertSources(
                    imported.sources.mapIndexed { z, src ->
                        src.copy(id = 0L, sceneId = newSceneId, zOrder = z)
                    }
                )
            }
        }
        firstCreatedId
    }

    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        if (audioDao.countChannels() == 0) {
            audioDao.insertChannels(
                listOf(
                    AudioChannelEntity(
                        name = "Mic / Aux",
                        channelType = AudioChannelType.MIC.name,
                        volume = 0.90f,
                        noiseGateEnabled = true,
                        limiterEnabled = true,
                        sortOrder = 0
                    ),
                    AudioChannelEntity(
                        name = "Device Audio",
                        channelType = AudioChannelType.SYSTEM.name,
                        volume = 0.80f,
                        compressorEnabled = false,
                        limiterEnabled = true,
                        sortOrder = 1
                    ),
                    AudioChannelEntity(
                        name = "Scene Media",
                        channelType = AudioChannelType.MEDIA.name,
                        volume = 0.70f,
                        isMuted = true,
                        limiterEnabled = true,
                        sortOrder = 2
                    ),
                    AudioChannelEntity(
                        name = "Master Out",
                        channelType = AudioChannelType.MASTER.name,
                        volume = 1.0f,
                        limiterEnabled = true,
                        sortOrder = 3
                    )
                )
            )
        }
    }

    suspend fun createScene(name: String, subtitle: String, accentHex: String, sortOrder: Int): Long {
        // New scenes start empty (0 sources), matching OBS Studio behavior.
        return sceneDao.insertScene(
            SceneEntity(
                name = name.trim().ifEmpty { "Scene ${sortOrder + 1}" },
                subtitle = subtitle.ifBlank { "Empty Scene" },
                sortOrder = sortOrder,
                accentHex = accentHex,
                isBuiltIn = false
            )
        )
    }

    suspend fun duplicateScene(scene: SceneEntity, nextSortOrder: Int): Long {
        val newId = sceneDao.insertScene(
            scene.copy(
                id = 0,
                name = "${scene.name} Copy",
                sortOrder = nextSortOrder,
                isBuiltIn = false
            )
        )
        val existingSources = sourceDao.getSourcesForScene(scene.id)
        if (existingSources.isNotEmpty()) {
            sourceDao.insertSources(existingSources.map { it.copy(id = 0, sceneId = newId) })
        }
        return newId
    }

    suspend fun updateScene(scene: SceneEntity) = sceneDao.updateScene(scene)

    suspend fun deleteScene(scene: SceneEntity) = sceneDao.deleteScene(scene)

    suspend fun addSource(source: SourceEntity): Long = sourceDao.insertSource(source)

    suspend fun updateSource(source: SourceEntity) = sourceDao.updateSource(source)

    suspend fun deleteSource(source: SourceEntity) = sourceDao.deleteSource(source)

    suspend fun updateAudioChannel(channel: AudioChannelEntity) = audioDao.updateChannel(channel)

    suspend fun saveRecording(recording: RecordingEntity): Long = recordingDao.insertRecording(recording)

    suspend fun renameRecording(recording: RecordingEntity, newTitle: String) {
        recordingDao.updateRecording(recording.copy(title = newTitle.trim().ifEmpty { recording.title }))
    }

    suspend fun deleteRecording(recording: RecordingEntity) = withContext(Dispatchers.IO) {
        runCatching {
            val uri = Uri.parse(recording.mediaUri)
            if (uri.scheme == "content") {
                context.contentResolver.delete(uri, null, null)
            }
        }
        recordingDao.deleteRecording(recording)
    }

    /**
     * Imports any existing DualScreen videos from MediaStore (Movies/DualScreen) that are
     * owned by this app and not yet indexed in Room. Zero broad storage permissions needed.
     */
    suspend fun syncMediaStoreRecordings() = withContext(Dispatchers.IO) {
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.RELATIVE_PATH
        )
        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?",
                arrayOf("%DualScreen%"),
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(collection, id).toString()
                    if (recordingDao.findByUri(uri) == null) {
                        val name = cursor.getString(nameCol) ?: "DualScreen_$id.mp4"
                        val duration = cursor.getLong(durCol)
                        val size = cursor.getLong(sizeCol)
                        val width = cursor.getInt(wCol)
                        val height = cursor.getInt(hCol)
                        val dateAdded = cursor.getLong(dateCol) * 1000L
                        if (size > 0L) {
                            recordingDao.insertRecording(
                                RecordingEntity(
                                    title = name.removeSuffix(".mp4"),
                                    mediaUri = uri,
                                    durationMs = duration,
                                    fileSizeBytes = size,
                                    width = if (width > 0) width else 1080,
                                    height = if (height > 0) height else 1920,
                                    fps = 60,
                                    bitrateKbps = 8000,
                                    encoder = "H.264 AVC",
                                    sceneName = "DualScreen",
                                    createdAt = if (dateAdded > 0) dateAdded else System.currentTimeMillis()
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

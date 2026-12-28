package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SourceType(val displayName: String) {
    DISPLAY("Display Capture"),
    CAMERA("Facecam"),
    IMAGE("Image Overlay"),
    TEXT("Text Banner"),
    COLOR("Color Backdrop"),
    CLOCK("Live Clock"),
    AUDIO_BAR("Audio Meter")
}

enum class TransitionType(val displayName: String) {
    CUT("Cut"),
    FADE("Fade"),
    SLIDE("Slide"),
    ZOOM("Zoom")
}

enum class AudioChannelType(val displayName: String) {
    MIC("Mic / Aux"),
    SYSTEM("Device Audio"),
    MEDIA("Media Source"),
    MASTER("Master Bus")
}

enum class ResolutionPreset(val label: String, val shortEdge: Int) {
    HD_720("720p HD", 720),
    FHD_1080("1080p FHD", 1080),
    QHD_1440("1440p QHD", 1440),
    NATIVE("Native", 0)
}

@Entity(tableName = "scenes")
data class SceneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val subtitle: String = "Broadcast Scene",
    val sortOrder: Int = 0,
    val accentHex: String = "#22D3EE",
    val transitionType: String = TransitionType.FADE.name,
    val isBuiltIn: Boolean = false
)

@Entity(
    tableName = "sources",
    foreignKeys = [
        ForeignKey(
            entity = SceneEntity::class,
            parentColumns = ["id"],
            childColumns = ["sceneId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sceneId")]
)
data class SourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sceneId: Long,
    val name: String,
    val type: String,
    val isVisible: Boolean = true,
    val isLocked: Boolean = false,
    val zOrder: Int = 0,
    val xFraction: Float = 0.0f,
    val yFraction: Float = 0.0f,
    val widthFraction: Float = 1.0f,
    val heightFraction: Float = 1.0f,
    val scale: Float = 1.0f,
    val opacity: Float = 1.0f,
    val cornerRadiusDp: Float = 0f,
    val borderHex: String = "#22D3EE",
    val borderWidthDp: Float = 0f,
    val tintHex: String = "#151822",
    val textContent: String = "",
    val imageUri: String = "",
    val chromaKeyEnabled: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f
)

@Entity(tableName = "audio_channels")
data class AudioChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val channelType: String,
    val volume: Float = 0.85f,
    val isMuted: Boolean = false,
    val noiseGateEnabled: Boolean = false,
    val compressorEnabled: Boolean = false,
    val limiterEnabled: Boolean = true,
    val monoDownmix: Boolean = false,
    val syncOffsetMs: Int = 0,
    val sortOrder: Int = 0
)

@Entity(tableName = "recordings")
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val mediaUri: String,
    val durationMs: Long,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrateKbps: Int,
    val encoder: String,
    val sceneName: String,
    val createdAt: Long = System.currentTimeMillis(),
    val isReplayClip: Boolean = false
)

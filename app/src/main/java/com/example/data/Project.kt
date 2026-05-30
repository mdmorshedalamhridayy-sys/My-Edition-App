package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class Project(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val aspectRatio: String = "16:9", // "16:9", "9:16", "1:1"
    val durationMs: Long = 15000L, // default 15s duration
    val videoUri: String? = null, // Real video path if selected
    val selectedStockVideo: String = "synthwave", // "synthwave", "cyberpunk", "nature"
    val filterType: String = "none", // "none", "sepia", "neon", "mono", "vintage", "glitch"
    val volume: Float = 0.8f,
    val audioTrackName: String = "None", // "Lofi Dream", "Synth Wave", "Cinematic", "None"
    val subtitlesJson: String = "[]", // Serialized list of Subtitle objects
    val textsJson: String = "[]", // Serialized list of TextOverlay objects
    val stickersJson: String = "[]", // Serialized list of StickerOverlay objects
    val bgRemoved: Boolean = false,
    val bgTemplateName: String = "none", // "none", "cyberpunk_neon", "matrix_rain", "space_stars"
    val isExported: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

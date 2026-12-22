package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String, // PHOTO, VIDEO, TEMPLATE
    val mediaUrisJson: String = "[]",
    val templateId: String? = null,
    val thumbnailPath: String? = null,
    val exportedPath: String? = null,
    val filterId: String = "original",
    val adjustmentsJson: String = "{}",
    val overlayText: String = "",
    val overlaySubtitle: String = "",
    val musicTrackId: String = "none",
    val durationMs: Long = 0L,
    val resolution: String = "1080p",
    val aspectLabel: String = "9:16",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorite_templates")
data class FavoriteTemplateEntity(
    @PrimaryKey val templateId: String,
    val savedAt: Long = System.currentTimeMillis()
)

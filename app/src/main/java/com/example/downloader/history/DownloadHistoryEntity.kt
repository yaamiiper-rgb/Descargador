package com.example.downloader.history

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "download_history")
data class DownloadHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val platform: String,
    val format: String,
    val quality: String,
    val timestamp: Long = System.currentTimeMillis(),
    val sourceUrl: String
)

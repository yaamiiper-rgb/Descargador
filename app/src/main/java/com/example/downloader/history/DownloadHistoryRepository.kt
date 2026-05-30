package com.example.downloader.history

import kotlinx.coroutines.flow.Flow

class DownloadHistoryRepository(private val dao: DownloadHistoryDao) {
    val allHistory: Flow<List<DownloadHistoryEntity>> = dao.getAllHistory()

    suspend fun insert(history: DownloadHistoryEntity) {
        dao.insert(history)
    }

    suspend fun delete(id: Int) {
        dao.delete(id)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }
}

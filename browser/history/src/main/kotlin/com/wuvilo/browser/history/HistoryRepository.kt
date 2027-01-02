package com.wuvilo.browser.history

import com.wuvilo.core.database.HistoryDao
import com.wuvilo.core.database.HistoryEntity
import com.wuvilo.core.model.HistoryEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HistoryRepository(private val dao: HistoryDao) {
    val recent: Flow<List<HistoryEntry>> = dao.observeRecent().map { list ->
        list.map { HistoryEntry(it.id, it.url, it.title, it.visitedAt, it.visitCount) }
    }

    suspend fun recordVisit(url: String, title: String) {
        if (!url.startsWith("http")) return
        dao.insert(HistoryEntity(url = url, title = title.ifBlank { url }, visitedAt = System.currentTimeMillis(), visitCount = 1))
    }

    suspend fun clearAll() = dao.clearAll()
}

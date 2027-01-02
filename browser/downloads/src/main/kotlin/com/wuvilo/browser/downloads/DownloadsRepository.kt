package com.wuvilo.browser.downloads

import com.wuvilo.core.database.DownloadDao
import com.wuvilo.core.database.DownloadEntity
import com.wuvilo.core.model.DownloadItem
import com.wuvilo.core.model.DownloadStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DownloadsRepository(private val dao: DownloadDao) {
    val all: Flow<List<DownloadItem>> = dao.observeAll().map { list ->
        list.map {
            DownloadItem(
                id = it.id,
                url = it.url,
                fileName = it.fileName,
                mimeType = it.mimeType,
                totalBytes = it.totalBytes,
                downloadedBytes = it.downloadedBytes,
                status = runCatching { DownloadStatus.valueOf(it.status) }.getOrDefault(DownloadStatus.QUEUED),
                destinationUri = it.destinationUri,
                createdAt = it.createdAt,
            )
        }
    }

    suspend fun save(item: DownloadItem) {
        dao.upsert(
            DownloadEntity(
                id = item.id,
                url = item.url,
                fileName = item.fileName,
                mimeType = item.mimeType,
                totalBytes = item.totalBytes,
                downloadedBytes = item.downloadedBytes,
                status = item.status.name,
                destinationUri = item.destinationUri,
                createdAt = item.createdAt,
            ),
        )
    }

    suspend fun remove(id: String) = dao.deleteById(id)
}

package com.wuvilo.browser.bookmarks

import com.wuvilo.core.database.BookmarkDao
import com.wuvilo.core.database.BookmarkEntity
import com.wuvilo.core.model.Bookmark
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BookmarksRepository(private val dao: BookmarkDao) {
    val all: Flow<List<Bookmark>> = dao.observeAll().map { list ->
        list.map { Bookmark(it.id, it.url, it.title, it.folderName, it.spaceId, it.isPinned, it.createdAt) }
    }

    suspend fun add(bookmark: Bookmark) {
        dao.insert(
            BookmarkEntity(
                url = bookmark.url,
                title = bookmark.title,
                folderName = bookmark.folderName,
                spaceId = bookmark.spaceId,
                isPinned = bookmark.isPinned,
                createdAt = bookmark.createdAt,
            ),
        )
    }

    suspend fun delete(id: Long) = dao.deleteById(id)
}

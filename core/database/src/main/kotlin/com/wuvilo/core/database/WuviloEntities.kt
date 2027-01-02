package com.wuvilo.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tabs")
data class TabEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val spaceId: String,
    val isPinned: Boolean,
    val isHibernated: Boolean,
    val isDesktopMode: Boolean,
    val faviconUrl: String?,
    val lastAccessedAt: Long,
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val visitedAt: Long,
    val visitCount: Int,
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val folderName: String,
    val spaceId: String,
    val isPinned: Boolean,
    val createdAt: Long,
)

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String?,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val status: String,
    val destinationUri: String?,
    val createdAt: Long,
)

@Entity(tableName = "search_engines")
data class SearchEngineEntity(
    @PrimaryKey val id: String,
    val name: String,
    val searchUrlTemplate: String,
    val homeUrl: String,
    val privacySummaryAr: String,
    val isDefault: Boolean,
)

@Entity(tableName = "extensions")
data class ExtensionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val version: String,
    val description: String,
    val developer: String,
    val source: String,
    val installUrl: String?,
    val iconUrl: String?,
    val isEnabled: Boolean,
    val allowedInPrivateBrowsing: Boolean,
    val compatibilityStatus: String,
    val compatibilityNotesAr: String,
    val permissionsJoined: String,
    val updatedAt: Long,
)

@Entity(tableName = "permissions", primaryKeys = ["origin", "permissionType"])
data class PermissionEntity(
    val origin: String,
    val permissionType: String,
    val isGranted: Boolean,
    val updatedAt: Long,
)

@Entity(tableName = "settings")
data class SettingEntryEntity(
    @PrimaryKey val key: String,
    val value: String,
    val updatedAt: Long,
)

@Entity(tableName = "reading_list")
data class ReadingListEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val title: String,
    val excerpt: String,
    val savedAt: Long,
)

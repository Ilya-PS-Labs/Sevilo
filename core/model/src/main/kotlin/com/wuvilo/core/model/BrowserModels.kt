package com.wuvilo.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class SpaceType(val id: String, val labelAr: String, val labelEn: String) {
    HOME("home", "الرئيسية", "Home"),
    WORK("work", "العمل", "Work"),
    VACATION("vacation", "الإجازة", "Vacation"),
    PRIVATE("private", "الخاص", "Private"),
}

@Serializable
data class WuviloTab(
    val id: String,
    val title: String,
    val url: String,
    val spaceId: String = SpaceType.HOME.id,
    val isPrivate: Boolean = false,
    val isPinned: Boolean = false,
    val isHibernated: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isPlayingAudio: Boolean = false,
    val isReaderModeAvailable: Boolean = false,
    val isDesktopMode: Boolean = false,
    val faviconUrl: String? = null,
    val lastAccessedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class SearchEngine(
    val id: String,
    val name: String,
    val searchUrlTemplate: String,
    val homeUrl: String,
    val privacySummaryAr: String,
    val isDefault: Boolean = false,
) {
    companion object {
        val BUILT_IN: List<SearchEngine> = listOf(
            SearchEngine("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=%s", "https://duckduckgo.com", "خصوصية عالية بدون تتبع", isDefault = true),
            SearchEngine("google", "Google", "https://www.google.com/search?q=%s", "https://www.google.com", "أوسع نتائج بحث وتغطية"),
            SearchEngine("brave", "Brave Search", "https://search.brave.com/search?q=%s", "https://search.brave.com", "فهرس مستقل بدون تتبع"),
            SearchEngine("ecosia", "Ecosia", "https://www.ecosia.org/search?q=%s", "https://www.ecosia.org", "يزرع أشجاراً مع كل بحث"),
            SearchEngine("kagi", "Kagi", "https://kagi.com/search?q=%s", "https://kagi.com", "بحث مدفوع بدون إعلانات"),
            SearchEngine("mojeek", "Mojeek", "https://www.mojeek.com/search?q=%s", "https://www.mojeek.com", "فهرس مستقل وصارم بالخصوصية"),
            SearchEngine("startpage", "Startpage", "https://www.startpage.com/sp/search?query=%s", "https://www.startpage.com", "نتائج Google بخصوصية كاملة"),
        )
    }
}

@Serializable
data class HistoryEntry(
    val id: Long = 0,
    val url: String,
    val title: String,
    val visitedAt: Long = System.currentTimeMillis(),
    val visitCount: Int = 1,
)

@Serializable
data class Bookmark(
    val id: Long = 0,
    val url: String,
    val title: String,
    val folderName: String = "المفضلة",
    val spaceId: String = SpaceType.HOME.id,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
enum class DownloadStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELED }

@Serializable
data class DownloadItem(
    val id: String,
    val url: String,
    val fileName: String,
    val mimeType: String? = null,
    val totalBytes: Long = -1L,
    val downloadedBytes: Long = 0L,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val destinationUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
data class SitePermission(
    val origin: String,
    val permissionType: String,
    val isGranted: Boolean,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Serializable
data class ReadingListItem(
    val id: Long = 0,
    val url: String,
    val title: String,
    val excerpt: String = "",
    val savedAt: Long = System.currentTimeMillis(),
)

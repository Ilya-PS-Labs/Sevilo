package com.wuvilo.browser.search

import com.wuvilo.core.model.SearchEngine

class SearchEngineProvider {
    val engines: List<SearchEngine> = SearchEngine.BUILT_IN

    fun byId(id: String): SearchEngine =
        engines.firstOrNull { it.id == id } ?: engines.first()

    fun localSuggestions(query: String, historyUrls: List<String>): List<String> {
        val trimmed = query.trim().lowercase()
        if (trimmed.isEmpty()) return emptyList()
        return historyUrls
            .filter { it.lowercase().contains(trimmed) }
            .distinct()
            .take(5)
    }
}

// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.engine.api

/**
 * Unified tab state consumed by the NexoWeb UI without coupling to a specific engine.
 */
data class TabState(
    val id: String,
    val url: String = "",
    val title: String = "",
    val progress: Int = 0,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = false,
    val isPrivate: Boolean = false,
    val desktopMode: Boolean = false,
    val blockedCount: Int = 0,
    val textZoom: Int = 100,
    val imagesEnabled: Boolean = true,
    val jsEnabled: Boolean = true,
    val error: String? = null,
    val isCrashed: Boolean = false,
    val keepAlive: Boolean = false
)

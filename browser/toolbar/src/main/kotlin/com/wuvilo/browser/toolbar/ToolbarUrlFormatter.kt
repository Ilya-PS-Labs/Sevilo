package com.wuvilo.browser.toolbar

import com.wuvilo.core.common.UrlUtils

object ToolbarUrlFormatter {
    fun displayLabel(url: String): String =
        if (url.isBlank() || url == "about:home" || url == "about:blank") {
            ""
        } else {
            UrlUtils.extractHost(url)
        }
}

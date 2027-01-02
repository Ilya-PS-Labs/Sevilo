package com.wuvilo.core.common

sealed interface WuviloResult<out T> {
    data class Success<T>(val data: T) : WuviloResult<T>
    data class Error(val message: String, val cause: Throwable? = null) : WuviloResult<Nothing>
}

inline fun <T> runWuviloCatching(block: () -> T): WuviloResult<T> = try {
    WuviloResult.Success(block())
} catch (t: Throwable) {
    WuviloResult.Error(message = t.message ?: "Unexpected error", cause = t)
}

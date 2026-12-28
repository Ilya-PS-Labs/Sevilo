// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb

import android.app.Activity
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.SystemClock
import android.webkit.CookieManager
import android.webkit.URLUtil
import org.json.JSONArray
import org.json.JSONObject

/**
 * Built-in Smart Download Manager for NexoWeb (v7).
 * - Copies WebView session cookies into DownloadManager requests (fixes 403/HTML downloads).
 * - Queries live progress, byte counts, and status directly from Android DownloadManager.
 * - Supports opening completed files directly inside the OS viewer and removing records.
 */
object NexoDownloadManager {
    private const val PREF_KEY = "nexo_downloads_history"
    private var cache: JSONArray? = null
    private var cacheAt = 0L

    fun promptAndDownload(
        activity: Activity,
        url: String,
        userAgent: String? = null,
        contentDisposition: String? = null,
        mimeType: String? = null,
        isPrivate: Boolean = false,
        onNotify: (String) -> Unit
    ) {
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
        val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
        NexoDialog.showActions(
            activity = activity,
            title = "تنزيل ذكي — $fileName",
            subtitle = "$host · ${mimeType ?: "file"}",
            items = listOf(
                "بدء التنزيل السريع (مجلد Downloads)" to {
                    enqueue(activity, url, fileName, userAgent, mimeType, isPrivate, onNotify)
                },
                "نسخ رابط التنزيل" to {
                    val cm = activity.getSystemService(ClipboardManager::class.java)
                    cm?.setPrimaryClip(ClipData.newPlainText("url", url))
                    onNotify("تم نسخ رابط التنزيل")
                },
                "مشاركة الرابط" to {
                    runCatching {
                        activity.startActivity(
                            Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url), null)
                        )
                    }.onFailure { onNotify("لا يوجد تطبيق مشاركة متاح") }
                },
                "فتح التنزيلات السابقة" to {
                    runCatching { activity.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
                }
            )
        )
    }

    fun enqueue(
        context: Context,
        url: String,
        fileName: String,
        userAgent: String? = null,
        mimeType: String? = null,
        isPrivate: Boolean = false,
        onNotify: (String) -> Unit
    ): Boolean {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
            onNotify("رابط التنزيل غير مدعوم مباشرة")
            return false
        }
        val cookie = if (isPrivate) null else runCatching { CookieManager.getInstance().getCookie(url) }.getOrNull()
        val parsedUri = runCatching { Uri.parse(url) }.getOrNull()
        val host = parsedUri?.host
        val scheme = parsedUri?.scheme?.lowercase() ?: "https"
        val safeName = fileName
            .replace(Regex("[/\\\\\\p{Cntrl}]+"), "_")
            .replace("..", "_")
            .trim()
            .take(120)
            .ifBlank { "download_${System.currentTimeMillis()}" }

        fun buildReq(publicDir: Boolean): DownloadManager.Request =
            DownloadManager.Request(Uri.parse(url)).apply {
                if (!userAgent.isNullOrBlank()) addRequestHeader("User-Agent", userAgent)
                if (!cookie.isNullOrBlank()) addRequestHeader("Cookie", cookie)
                if (!host.isNullOrBlank()) addRequestHeader("Referer", "$scheme://$host/")
                if (!mimeType.isNullOrBlank() && mimeType != "application/octet-stream") setMimeType(mimeType)
                setTitle(safeName)
                setDescription("NexoWeb Smart Download")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
                if (publicDir) {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, safeName)
                    @Suppress("DEPRECATION")
                    allowScanningByMediaScanner()
                } else {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, safeName)
                }
            }

        return runCatching {
            val dm = context.getSystemService(DownloadManager::class.java) ?: return false
            val downloadId = dm.enqueue(buildReq(publicDir = true))
            if (!isPrivate) record(context, downloadId, safeName, url, mimeType ?: "file")
            onNotify("بدأ التنزيل: $safeName")
            true
        }.getOrElse {
            runCatching {
                val dm = context.getSystemService(DownloadManager::class.java) ?: return false
                val downloadId = dm.enqueue(buildReq(publicDir = false))
                if (!isPrivate) record(context, downloadId, safeName, url, mimeType ?: "file")
                onNotify("بدأ التنزيل: $safeName")
                true
            }.getOrElse { err ->
                onNotify("فشل بدء التنزيل: ${err.localizedMessage ?: "خطأ"}")
                false
            }
        }
    }

    fun openDownloadedFile(context: Context, downloadId: Long): Boolean {
        return runCatching {
            val dm = context.getSystemService(DownloadManager::class.java) ?: return false
            val uri = dm.getUriForDownloadedFile(downloadId) ?: return false
            val mime = dm.getMimeTypeForDownloadedFile(downloadId) ?: "*/*"
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, "فتح الملف"))
            true
        }.getOrDefault(false)
    }

    fun removeRecord(context: Context, downloadId: Long) {
        val prefs = context.getSharedPreferences("nexo", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(PREF_KEY, "[]")) }.getOrDefault(JSONArray())
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optLong("id", -1L) != downloadId) out.put(o)
        }
        cache = null
        prefs.edit().putString(PREF_KEY, out.toString()).apply()
    }

    private fun record(context: Context, id: Long, name: String, url: String, mime: String) {
        val prefs = context.getSharedPreferences("nexo", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(PREF_KEY, "[]")) }.getOrDefault(JSONArray())
        val obj = JSONObject().apply {
            put("id", id)
            put("name", name)
            put("url", url)
            put("mime", mime)
            put("time", System.currentTimeMillis())
        }
        val out = JSONArray().apply { put(obj) }
        for (i in 0 until arr.length().coerceAtMost(49)) {
            out.put(arr.get(i))
        }
        cache = null
        prefs.edit().putString(PREF_KEY, out.toString()).apply()
    }

    /** Returns recorded downloads enriched with LIVE progress/status from DownloadManager.Query. */
    fun historyJson(context: Context): JSONArray {
        cache?.let { if (SystemClock.elapsedRealtime() - cacheAt < 1000) return it }
        val prefs = context.getSharedPreferences("nexo", Context.MODE_PRIVATE)
        val arr = runCatching { JSONArray(prefs.getString(PREF_KEY, "[]")) }.getOrDefault(JSONArray())
        val dm = context.getSystemService(DownloadManager::class.java)
        val out = JSONArray()
        for (i in 0 until arr.length()) {
            val src = arr.optJSONObject(i) ?: continue
            val obj = JSONObject(src.toString())
            val id = obj.optLong("id", -1L)
            var statusStr = "unknown"
            var bytes = 0L
            var total = -1L
            if (dm != null && id > 0) {
                runCatching {
                    val q = DownloadManager.Query().setFilterById(id)
                    dm.query(q)?.use { c ->
                        if (c.moveToFirst()) {
                            val stIdx = c.getColumnIndex(DownloadManager.COLUMN_STATUS)
                            val bIdx = c.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                            val tIdx = c.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                            if (bIdx >= 0) bytes = c.getLong(bIdx)
                            if (tIdx >= 0) total = c.getLong(tIdx)
                            val st = if (stIdx >= 0) c.getInt(stIdx) else -1
                            statusStr = when (st) {
                                DownloadManager.STATUS_RUNNING -> "running"
                                DownloadManager.STATUS_PENDING -> "pending"
                                DownloadManager.STATUS_PAUSED -> "paused"
                                DownloadManager.STATUS_SUCCESSFUL -> "done"
                                DownloadManager.STATUS_FAILED -> "failed"
                                else -> "unknown"
                            }
                        }
                    }
                }
            }
            val pct = if (statusStr == "done") 100 else if (total > 0) ((bytes * 100L) / total).toInt().coerceIn(0, 100) else 0
            obj.put("status", statusStr)
            obj.put("bytes", bytes)
            obj.put("total", total)
            obj.put("percent", pct)
            out.put(obj)
        }
        cache = out
        cacheAt = SystemClock.elapsedRealtime()
        return out
    }

    fun clearHistory(context: Context) {
        cache = null
        context.getSharedPreferences("nexo", Context.MODE_PRIVATE).edit().remove(PREF_KEY).apply()
    }
}

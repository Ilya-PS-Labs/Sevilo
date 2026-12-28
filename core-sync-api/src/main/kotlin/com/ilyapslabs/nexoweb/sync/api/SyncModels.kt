// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb.sync.api

/**
 * عنصر قياسي قابل للدمج الذكي بين جهازين دون فقدان بيانات أو تكرار.
 */
interface SyncableRecord {
    val syncId: String
    val updatedAt: Long
    val isDeleted: Boolean
}

data class MergeReport<T : SyncableRecord>(
    val merged: List<T>,
    val addedCount: Int,
    val updatedCount: Int,
    val deletedCount: Int
)

/**
 * محرك دمج ذكي (Last-Write-Wins مع Tombstones): الأحدث تاريخاً يفوز دائماً.
 */
object SmartMerger {
    fun <T : SyncableRecord> merge(local: List<T>, incoming: List<T>): MergeReport<T> {
        val map = local.associateBy { it.syncId }.toMutableMap()
        var added = 0
        var updated = 0
        var deleted = 0

        for (item in incoming) {
            val current = map[item.syncId]
            if (current == null) {
                map[item.syncId] = item
                if (item.isDeleted) deleted++ else added++
            } else if (item.updatedAt > current.updatedAt) {
                map[item.syncId] = item
                when {
                    item.isDeleted && !current.isDeleted -> deleted++
                    !(item.isDeleted && current.isDeleted) -> updated++
                }
            }
        }
        return MergeReport(
            merged = map.values.toList(),
            addedCount = added,
            updatedCount = updated,
            deletedCount = deleted
        )
    }
}

/**
 * عقد موحّد لكل موصلات BYODB (WebDAV, S3, SAF Folder, Custom REST API).
 */
interface SyncProvider {
    val providerId: String
    suspend fun pushBackup(encryptedBytes: ByteArray): Result<Unit>
    suspend fun pullBackup(): Result<ByteArray?>
}

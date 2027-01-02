package com.wuvilo.extensions.repository

import com.wuvilo.core.database.ExtensionDao
import com.wuvilo.core.database.ExtensionEntity
import com.wuvilo.core.model.CompatibilityStatus
import com.wuvilo.core.model.ExtensionInfo
import com.wuvilo.core.model.ExtensionSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ExtensionRepository(private val extensionDao: ExtensionDao) {

    val installedExtensions: Flow<List<ExtensionInfo>> =
        extensionDao.observeAll().map { entities -> entities.map { it.toModel() } }

    suspend fun save(extension: ExtensionInfo) {
        extensionDao.upsert(extension.toEntity())
    }

    suspend fun remove(extensionId: String) {
        extensionDao.deleteById(extensionId)
    }

    companion object {
        /** Curated discovery catalog sourced from official Mozilla AMO only. */
        val FEATURED_AMO_CATALOG: List<ExtensionInfo> = listOf(
            ExtensionInfo(
                id = "uBlock0@raymondhill.net",
                name = "uBlock Origin",
                version = "1.62.0",
                description = "حجب الإعلانات والمتتبعات بكفاءة عالية واستهلاك منخفض للذاكرة",
                developer = "Raymond Hill",
                source = ExtensionSource.MOZILLA_AMO,
                installUrl = "https://addons.mozilla.org/firefox/downloads/latest/ublock-origin/addon-607454-latest.xpi",
                permissions = listOf("storage", "tabs", "webRequest", "webRequestBlocking", "privacy", "<all_urls>"),
                compatibilityStatus = CompatibilityStatus.COMPATIBLE,
                compatibilityNotesAr = "متوافق بالكامل ومختبر على GeckoView",
            ),
            ExtensionInfo(
                id = "{446900e4-71c2-419f-a6a7-df9c091e268b}",
                name = "Bitwarden Password Manager",
                version = "2026.11.0",
                description = "مدير كلمات مرور مفتوح المصدر ومشفّر",
                developer = "Bitwarden Inc.",
                source = ExtensionSource.MOZILLA_AMO,
                installUrl = "https://addons.mozilla.org/firefox/downloads/latest/bitwarden-password-manager/latest.xpi",
                permissions = listOf("storage", "tabs", "activeTab", "clipboardWrite"),
                compatibilityStatus = CompatibilityStatus.COMPATIBLE,
                compatibilityNotesAr = "متوافق مع التخزين والتبويبات",
            ),
            ExtensionInfo(
                id = "addon@darkreader.org",
                name = "Dark Reader",
                version = "4.9.98",
                description = "الوضع الداكن الذكي لكل موقع إلكتروني",
                developer = "Dark Reader Ltd",
                source = ExtensionSource.MOZILLA_AMO,
                installUrl = "https://addons.mozilla.org/firefox/downloads/latest/darkreader/latest.xpi",
                permissions = listOf("storage", "tabs", "scripting", "<all_urls>"),
                compatibilityStatus = CompatibilityStatus.PARTIALLY_COMPATIBLE,
                compatibilityNotesAr = "يعمل على معظم المواقع؛ بعض التأثيرات الرسومية قد تبطئ التصفح على الأجهزة الضعيفة",
            ),
        )
    }

    private fun ExtensionEntity.toModel() = ExtensionInfo(
        id = id,
        name = name,
        version = version,
        description = description,
        developer = developer,
        source = runCatching { ExtensionSource.valueOf(source) }.getOrDefault(ExtensionSource.MOZILLA_AMO),
        installUrl = installUrl,
        iconUrl = iconUrl,
        isInstalled = true,
        isEnabled = isEnabled,
        allowedInPrivateBrowsing = allowedInPrivateBrowsing,
        permissions = if (permissionsJoined.isBlank()) emptyList() else permissionsJoined.split(","),
        compatibilityStatus = runCatching { CompatibilityStatus.valueOf(compatibilityStatus) }.getOrDefault(CompatibilityStatus.PENDING_TEST),
        compatibilityNotesAr = compatibilityNotesAr,
        updatedAt = updatedAt,
    )

    private fun ExtensionInfo.toEntity() = ExtensionEntity(
        id = id,
        name = name,
        version = version,
        description = description,
        developer = developer,
        source = source.name,
        installUrl = installUrl,
        iconUrl = iconUrl,
        isEnabled = isEnabled,
        allowedInPrivateBrowsing = allowedInPrivateBrowsing,
        compatibilityStatus = compatibilityStatus.name,
        compatibilityNotesAr = compatibilityNotesAr,
        permissionsJoined = permissions.joinToString(","),
        updatedAt = updatedAt,
    )
}

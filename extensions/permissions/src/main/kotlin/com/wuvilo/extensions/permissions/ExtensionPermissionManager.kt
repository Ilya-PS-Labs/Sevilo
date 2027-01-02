package com.wuvilo.extensions.permissions

import com.wuvilo.core.model.ExtensionInfo

/**
 * Evaluates human-readable permission descriptions & explicit approval state.
 */
object ExtensionPermissionManager {

    private val LABELS_AR = mapOf(
        "storage" to "تخزين بيانات الإضافة محلياً",
        "tabs" to "قراءة وإدارة علامات التبويب",
        "activeTab" to "الوصول إلى التبويب النشط عند الطلب فقط",
        "webRequest" to "فحص طلبات الشبكة",
        "webRequestBlocking" to "حجب أو تعديل طلبات الشبكة (مانع إعلانات)",
        "cookies" to "إدارة ملفات تعريف الارتباط",
        "downloads" to "إدارة التنزيلات",
        "clipboardWrite" to "النسخ إلى الحافظة",
        "scripting" to "تشغيل نصوص مساعدة في الصفحات",
        "<all_urls>" to "الوصول إلى جميع المواقع الإلكترونية",
    )

    fun describePermissionAr(permission: String): String =
        LABELS_AR[permission] ?: "صلاحية إضافية: $permission"

    fun requiresUserApproval(extension: ExtensionInfo): Boolean =
        extension.pendingPermissions.isNotEmpty()
}

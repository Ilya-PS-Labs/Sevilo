package com.wuvilo.extensions.manager

import com.wuvilo.core.common.WuviloResult
import com.wuvilo.core.model.ExtensionInfo
import com.wuvilo.core.model.ExtensionSource
import com.wuvilo.extensions.compatibility.ManifestCompatibilityChecker
import com.wuvilo.extensions.installer.SignedXpiInstaller
import com.wuvilo.extensions.repository.ExtensionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController

/**
 * Integrates directly with Mozilla GeckoView's official [WebExtensionController],
 * [WebExtension], and [WebExtensionController.PromptDelegate].
 *
 * Strictly enforces signature verification and three-tier compatibility reporting.
 */
class WuviloExtensionManager(
    runtime: GeckoRuntime,
    private val repository: ExtensionRepository,
    private val scope: CoroutineScope,
    private val onPermissionPrompt: (
        extension: WebExtension,
        permissions: List<String>,
        callback: (Boolean) -> Unit,
    ) -> Unit = { _, _, cb -> cb(false) },
) {
    private val controller: WebExtensionController = runtime.webExtensionController
    private val activeExtensions = mutableMapOf<String, WebExtension>()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val catalog: List<ExtensionInfo> = ExtensionRepository.FEATURED_AMO_CATALOG
    val installed = repository.installedExtensions

    init {
        controller.promptDelegate = object : WebExtensionController.PromptDelegate {
            override fun onInstallPrompt(
                extension: WebExtension,
            ): org.mozilla.geckoview.GeckoResult<WebExtensionController.AllowOrDeny> {
                val result = org.mozilla.geckoview.GeckoResult<WebExtensionController.AllowOrDeny>()
                val perms = extension.metaData.permissions.toList()
                onPermissionPrompt(extension, perms) { approved ->
                    result.complete(
                        if (approved) WebExtensionController.AllowOrDeny.ALLOW
                        else WebExtensionController.AllowOrDeny.DENY,
                    )
                }
                return result
            }
        }
        restoreInstalledExtensions()
    }

    fun restoreInstalledExtensions() {
        controller.list().accept(
            { list ->
                list?.forEach { ext ->
                    activeExtensions[ext.id] = ext
                    syncMetadataToRepository(ext)
                }
            },
            { err ->
                _statusMessage.value = "تعذر استعادة الإضافات: ${err?.message ?: "خطأ غير معروف"}"
            },
        )
    }

    fun installFromUrl(
        url: String,
        source: ExtensionSource = ExtensionSource.MOZILLA_AMO,
        onResult: (WuviloResult<ExtensionInfo>) -> Unit,
    ) {
        when (val decision = SignedXpiInstaller.verifyInstallOrigin(url, source)) {
            is SignedXpiInstaller.VerificationDecision.Rejected -> {
                _statusMessage.value = decision.reasonAr
                onResult(WuviloResult.Error(decision.reasonAr))
                return
            }
            is SignedXpiInstaller.VerificationDecision.Approved -> {
                controller.install(decision.url).accept(
                    { ext ->
                        if (ext != null) {
                            activeExtensions[ext.id] = ext
                            val model = buildExtensionInfo(ext, source)
                            scope.launch { repository.save(model) }
                            _statusMessage.value = "تم تثبيت ${model.name} (${model.compatibilityStatus.labelAr})"
                            onResult(WuviloResult.Success(model))
                        } else {
                            onResult(WuviloResult.Error("فشل تثبيت الإضافة"))
                        }
                    },
                    { err ->
                        val msg = "تعذر تثبيت الإضافة: ${err?.message ?: "خطأ في التوقيع أو التوافق"}"
                        _statusMessage.value = msg
                        onResult(WuviloResult.Error(msg, err))
                    },
                )
            }
        }
    }

    fun setEnabled(extensionId: String, enabled: Boolean) {
        val ext = activeExtensions[extensionId] ?: return
        val action = if (enabled) {
            controller.enable(ext, WebExtensionController.EnableSource.USER)
        } else {
            controller.disable(ext, WebExtensionController.EnableSource.USER)
        }
        action.accept(
            { updated ->
                if (updated != null) {
                    activeExtensions[updated.id] = updated
                    syncMetadataToRepository(updated)
                }
            },
            { err -> _statusMessage.value = "تعذر تغيير حالة الإضافة: ${err?.message}" },
        )
    }

    fun setAllowedInPrivateBrowsing(extensionId: String, allowed: Boolean) {
        val ext = activeExtensions[extensionId] ?: return
        controller.setAllowedInPrivateBrowsing(ext, allowed).accept(
            { updated ->
                if (updated != null) {
                    activeExtensions[updated.id] = updated
                    syncMetadataToRepository(updated)
                }
            },
            { err -> _statusMessage.value = "تعذر تحديث صلاحية التصفح الخاص: ${err?.message}" },
        )
    }

    fun uninstall(extensionId: String) {
        val ext = activeExtensions.remove(extensionId) ?: run {
            scope.launch { repository.remove(extensionId) }
            return
        }
        controller.uninstall(ext).accept(
            {
                scope.launch { repository.remove(extensionId) }
                _statusMessage.value = "تمت إزالة الإضافة بنجاح"
            },
            { err -> _statusMessage.value = "تعذر إزالة الإضافة: ${err?.message}" },
        )
    }

    private fun syncMetadataToRepository(ext: WebExtension) {
        val info = buildExtensionInfo(ext, ExtensionSource.MOZILLA_AMO)
        scope.launch { repository.save(info) }
    }

    private fun buildExtensionInfo(ext: WebExtension, source: ExtensionSource): ExtensionInfo {
        val meta = ext.metaData
        val perms = meta.permissions.toList()
        val compat = ManifestCompatibilityChecker.evaluate(
            extensionId = ext.id,
            manifestVersion = 2,
            requestedPermissions = perms,
        )
        return ExtensionInfo(
            id = ext.id,
            name = meta.name ?: ext.id,
            version = meta.version ?: "0.0",
            description = meta.description ?: "",
            developer = meta.creatorName ?: "",
            source = source,
            isInstalled = true,
            isEnabled = meta.enabled,
            allowedInPrivateBrowsing = meta.allowedInPrivateBrowsing,
            permissions = perms,
            compatibilityStatus = compat.status,
            compatibilityNotesAr = compat.notesAr,
        )
    }
}

package com.wuvilo.features.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wuvilo.core.model.BarLayout
import com.wuvilo.core.model.BarMaterial
import com.wuvilo.core.model.CompatibilityStatus
import com.wuvilo.core.model.ExtensionInfo
import com.wuvilo.core.model.WuviloSettings
import com.wuvilo.design.components.WuviloGlassCard
import com.wuvilo.design.components.WuviloSettingToggleRow
import com.wuvilo.design.components.WuviloStatusBadge
import com.wuvilo.design.theme.LocalWuviloColors
import com.wuvilo.design.theme.parseAccentColor

@Composable
fun SettingsHubScreen(
    settings: WuviloSettings,
    geckoVersion: String,
    onUpdateSettings: ((WuviloSettings) -> WuviloSettings) -> Unit,
    onOpenExtensions: () -> Unit,
    onClearBrowsingData: () -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWuviloColors.current
    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = colors.ink)
            }
            Text("إعدادات ووفيلو", color = colors.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Appearance & Accent Swatches
            item {
                WuviloGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = colors.accent)
                        Text("المظهر واللون الأساسي", color = colors.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WuviloSettings.ACCENT_SWATCHES.forEach { (hex, label) ->
                            val selected = settings.accentHex.equals(hex, ignoreCase = true)
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(parseAccentColor(hex))
                                    .clickable { onUpdateSettings { it.copy(accentHex = hex) } },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Box(modifier = Modifier.size(12.dp).clip(CircleShape).background(colors.bg))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("تخطيط شريط البحث", color = colors.ink2, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BarLayout.entries.forEach { layout ->
                            val selected = settings.barLayout == layout
                            Surface(
                                modifier = Modifier.clickable { onUpdateSettings { it.copy(barLayout = layout) } },
                                color = if (selected) colors.accent.copy(alpha = 0.2f) else colors.surface2,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) colors.accent else colors.line),
                            ) {
                                Text(layout.labelAr, color = colors.ink, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("خامة الشريط", color = colors.ink2, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BarMaterial.entries.forEach { mat ->
                            val selected = settings.barMaterial == mat
                            Surface(
                                modifier = Modifier.clickable { onUpdateSettings { it.copy(barMaterial = mat) } },
                                color = if (selected) colors.accent.copy(alpha = 0.2f) else colors.surface2,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, if (selected) colors.accent else colors.line),
                            ) {
                                Text(mat.labelAr, color = colors.ink, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
            }

            // Extensions entry
            item {
                WuviloGlassCard(modifier = Modifier.clickable { onOpenExtensions() }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Rounded.Extension, contentDescription = null, tint = colors.accent)
                            Column {
                                Text("إضافات Firefox", color = colors.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("توافق واسع عبر WebExtensionController الرسمي", color = colors.ink2, fontSize = 12.sp)
                            }
                        }
                        WuviloStatusBadge("Maximum", colors.ok)
                    }
                }
            }

            // Privacy & Security
            item {
                WuviloGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = colors.ok)
                        Text("الخصوصية والأمان", color = colors.ink, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    }
                    WuviloSettingToggleRow(
                        title = "وضع HTTPS فقط",
                        subtitle = "حماية جميع الاتصالات بالتحقق القياسي من الشهادات",
                        checked = settings.privacy.httpsOnly,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(privacy = it.privacy.copy(httpsOnly = v)) } },
                    )
                    WuviloSettingToggleRow(
                        title = "حظر ملفات التتبع الخارجية",
                        checked = settings.privacy.blockThirdPartyCookies,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(privacy = it.privacy.copy(blockThirdPartyCookies = v)) } },
                    )
                    WuviloSettingToggleRow(
                        title = "التصفح الآمن",
                        checked = settings.privacy.safeBrowsingEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(privacy = it.privacy.copy(safeBrowsingEnabled = v)) } },
                    )
                }
            }

            // Clear data & About
            item {
                WuviloGlassCard {
                    Button(
                        onClick = onClearBrowsingData,
                        colors = ButtonDefaults.buttonColors(containerColor = colors.danger.copy(alpha = 0.2f), contentColor = colors.danger),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("مسح سجل التصفح")
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Wuvilo v1.0.0 · $geckoVersion", color = colors.ink2, fontSize = 12.sp)
                    Text("بدون حساب سحابي · البيانات محلية ومشفرة بـ Android Keystore", color = colors.ink3, fontSize = 11.sp)
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun ExtensionsScreen(
    catalog: List<ExtensionInfo>,
    installed: List<ExtensionInfo>,
    statusMessage: String?,
    onInstall: (ExtensionInfo) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onTogglePrivate: (String, Boolean) -> Unit,
    onUninstall: (String) -> Unit,
    onBack: () -> Unit,
) {
    val colors = LocalWuviloColors.current
    val installedIds = installed.map { it.id }.toSet()

    Column(modifier = Modifier.fillMaxSize().background(colors.bg)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع", tint = colors.ink)
            }
            Text("إضافات ووفيلو", color = colors.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        if (!statusMessage.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                color = colors.surface2,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(statusMessage, color = colors.ink, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (installed.isNotEmpty()) {
                item { Text("مثبّتة", color = colors.ink2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                items(installed, key = { "inst_${it.id}" }) { ext ->
                    ExtensionCard(
                        ext = ext,
                        isInstalled = true,
                        onInstall = {},
                        onToggleEnabled = { onToggleEnabled(ext.id, it) },
                        onTogglePrivate = { onTogglePrivate(ext.id, it) },
                        onUninstall = { onUninstall(ext.id) },
                    )
                }
            }

            item { Text("اكتشف إضافات Mozilla AMO", color = colors.ink2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            items(catalog.filterNot { it.id in installedIds }, key = { "cat_${it.id}" }) { ext ->
                ExtensionCard(
                    ext = ext,
                    isInstalled = false,
                    onInstall = { onInstall(ext) },
                    onToggleEnabled = {},
                    onTogglePrivate = {},
                    onUninstall = {},
                )
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun ExtensionCard(
    ext: ExtensionInfo,
    isInstalled: Boolean,
    onInstall: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit,
    onTogglePrivate: (Boolean) -> Unit,
    onUninstall: () -> Unit,
) {
    val colors = LocalWuviloColors.current
    val badgeColor = when (ext.compatibilityStatus) {
        CompatibilityStatus.COMPATIBLE -> colors.ok
        CompatibilityStatus.PARTIALLY_COMPATIBLE -> colors.warning
        CompatibilityStatus.UNSUPPORTED -> colors.danger
        CompatibilityStatus.PENDING_TEST -> colors.ink2
    }

    WuviloGlassCard {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(ext.name, color = colors.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text("الإصدار ${ext.version} · ${ext.developer}", color = colors.ink2, fontSize = 11.sp)
            }
            WuviloStatusBadge(ext.compatibilityStatus.labelAr, badgeColor)
        }
        Spacer(Modifier.height(6.dp))
        Text(ext.description, color = colors.ink2, fontSize = 13.sp)
        if (ext.compatibilityNotesAr.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(ext.compatibilityNotesAr, color = colors.ink3, fontSize = 11.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (isInstalled) {
            WuviloSettingToggleRow("تفعيل الإضافة", checked = ext.isEnabled, onCheckedChange = onToggleEnabled)
            WuviloSettingToggleRow("السماح في التصفح الخاص", checked = ext.allowedInPrivateBrowsing, onCheckedChange = onTogglePrivate)
            Button(
                onClick = onUninstall,
                colors = ButtonDefaults.buttonColors(containerColor = colors.danger.copy(alpha = 0.2f), contentColor = colors.danger),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("إزالة")
            }
        } else {
            Button(
                onClick = onInstall,
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.bg),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("تثبيت من Mozilla AMO", fontWeight = FontWeight.Bold)
            }
        }
    }
}

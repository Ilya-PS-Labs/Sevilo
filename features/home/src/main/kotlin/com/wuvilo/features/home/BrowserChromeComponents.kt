package com.wuvilo.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wuvilo.core.model.BarLayout
import com.wuvilo.core.model.BarMaterial
import com.wuvilo.core.model.SpaceType
import com.wuvilo.core.model.WuviloTab
import com.wuvilo.design.components.WuviloGlassCard
import com.wuvilo.design.icons.R as IconsR
import com.wuvilo.design.theme.LocalWuviloColors

/**
 * Adaptive Wuvilo OmniBar supporting 3 layouts (vertical/compact/island) × 4 materials.
 */
@Composable
fun WuviloOmniBar(
    query: String,
    engineId: String,
    layout: BarLayout,
    material: BarMaterial,
    isPrivate: Boolean,
    isLoading: Boolean,
    progress: Int,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenSettings: () -> Unit,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalWuviloColors.current
    val corner = when (layout) {
        BarLayout.ISLAND -> 999.dp
        BarLayout.COMPACT -> 20.dp
        BarLayout.VERTICAL -> 24.dp
    }

    WuviloGlassCard(
        modifier = modifier.fillMaxWidth().padding(horizontal = if (layout == BarLayout.ISLAND) 14.dp else 8.dp),
        material = material,
        cornerRadius = corner,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onOpenDrawer, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Menu, contentDescription = "القائمة الجانبية", tint = colors.ink)
            }

            Image(
                painter = painterResource(engineIconRes(engineId)),
                contentDescription = null,
                modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)),
            )

            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        if (isPrivate) "تصفح خاص — ابحث أو أدخل رابطاً" else "ابحث أو أدخل عنوان موقع...",
                        color = colors.ink2,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = TextStyle(color = colors.ink, fontSize = 14.sp),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (isLoading) {
                Text("$progress%", color = colors.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            } else {
                IconButton(onClick = onReload, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "تحديث", tint = colors.ink2, modifier = Modifier.size(18.dp))
                }
            }

            IconButton(onClick = onOpenTools, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.GridView, contentDescription = "أدوات التصفح", tint = colors.accent)
            }

            if (layout != BarLayout.COMPACT) {
                IconButton(onClick = onOpenSettings, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Settings, contentDescription = "الإعدادات", tint = colors.ink2, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private data class OrbTool(val id: String, val label: String, val icon: ImageVector)

/**
 * 2-page × 8-tool glass browser orb mirroring the Wuvilo HTML prototype.
 */
@Composable
fun PagedToolsOrb(
    material: BarMaterial,
    onToolSelected: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalWuviloColors.current
    var page by remember { mutableIntStateOf(0) }

    val page1 = listOf(
        OrbTool("translate", "ترجمة", Icons.Rounded.Translate),
        OrbTool("desktop", "سطح المكتب", Icons.Rounded.DesktopWindows),
        OrbTool("bookmark", "مفضلة", Icons.Rounded.BookmarkBorder),
        OrbTool("share", "مشاركة", Icons.Rounded.Share),
        OrbTool("reader", "وضع القراءة", Icons.Rounded.FindInPage),
        OrbTool("find", "بحث بالصفحة", Icons.Rounded.Search),
        OrbTool("pdf", "حفظ PDF", Icons.Rounded.PictureAsPdf),
        OrbTool("extensions", "الإضافات", Icons.Rounded.Extension),
    )
    val page2 = listOf(
        OrbTool("adblock", "حجب الإعلانات", Icons.Rounded.Shield),
        OrbTool("night", "وضع ليلي", Icons.Rounded.NightlightRound),
        OrbTool("customize", "تخصيص", Icons.Rounded.Palette),
        OrbTool("wallpaper", "الخلفية", Icons.Rounded.Wallpaper),
        OrbTool("sounds", "أصوات هادئة", Icons.Rounded.VolumeUp),
        OrbTool("downloads", "التنزيلات", Icons.Rounded.Download),
        OrbTool("settings", "الإعدادات", Icons.Rounded.Settings),
        OrbTool("reload", "إعادة تحميل", Icons.Rounded.Refresh),
    )

    val tools = if (page == 0) page1 else page2

    WuviloGlassCard(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        material = material,
        cornerRadius = 26.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("أدوات ووفيلو", color = colors.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (page == 0) "صفحة ١ / ٢" else "صفحة ٢ / ٢",
                    color = colors.accent,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable { page = if (page == 0) 1 else 0 }.padding(4.dp),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = colors.ink2, modifier = Modifier.size(18.dp))
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth().height(168.dp),
        ) {
            items(tools) { tool ->
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onToolSelected(tool.id) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Surface(
                        color = colors.surface2,
                        shape = CircleShape,
                        border = BorderStroke(1.dp, colors.line),
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(tool.icon, contentDescription = tool.label, tint = colors.ink, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(tool.label, color = colors.ink2, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/**
 * Wuvilo Sidebar Drawer: Spaces pill, tabs list with pin/close, new tab, settings & extensions shortcuts.
 */
@Composable
fun WuviloSidebarDrawerContent(
    tabs: List<WuviloTab>,
    selectedTabId: String?,
    activeSpaceId: String,
    isPrivateMode: Boolean,
    material: BarMaterial,
    onSelectSpace: (String) -> Unit,
    onSelectTab: (String) -> Unit,
    onTogglePin: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExtensions: () -> Unit,
    onCloseDrawer: () -> Unit,
) {
    val colors = LocalWuviloColors.current
    WuviloGlassCard(
        modifier = Modifier.width(300.dp).padding(12.dp),
        material = material,
        cornerRadius = 26.dp,
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(painter = painterResource(IconsR.drawable.wuvilo_mark), contentDescription = null, modifier = Modifier.size(28.dp))
                Text("ووفيلو", color = colors.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            IconButton(onClick = onCloseDrawer, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = colors.ink2)
            }
        }

        Spacer(Modifier.height(12.dp))

        // Spaces selector
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SpaceType.entries.forEach { space ->
                val selected = (space == SpaceType.PRIVATE && isPrivateMode) || (!isPrivateMode && activeSpaceId == space.id)
                Surface(
                    modifier = Modifier.weight(1f).clickable { onSelectSpace(space.id) },
                    color = if (selected) colors.accent.copy(alpha = 0.2f) else colors.surface2,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, if (selected) colors.accent else colors.line),
                ) {
                    Text(
                        space.labelAr,
                        color = if (selected) colors.ink else colors.ink2,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                        maxLines = 1,
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Tabs list
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            tabs.take(8).forEach { tab ->
                val isSelected = tab.id == selectedTabId
                Surface(
                    modifier = Modifier.fillMaxWidth().clickable { onSelectTab(tab.id) },
                    color = if (isSelected) colors.surface2 else Color.Transparent,
                    shape = RoundedCornerShape(14.dp),
                    border = if (isSelected) BorderStroke(1.dp, colors.accent.copy(alpha = 0.6f)) else null,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tab.title, color = colors.ink, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(tab.url, color = colors.ink2, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { onTogglePin(tab.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.PushPin, contentDescription = "تثبيت", tint = if (tab.isPinned) colors.accent else colors.ink2, modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { onCloseTab(tab.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "إغلاق", tint = colors.ink2, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                modifier = Modifier.weight(1f).clickable { onNewTab(isPrivateMode) },
                color = colors.accent,
                shape = RoundedCornerShape(14.dp),
            ) {
                Row(
                    modifier = Modifier.padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = colors.bg, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("تبويب جديد", color = colors.bg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
            IconButton(onClick = onOpenExtensions) {
                Icon(Icons.Rounded.Extension, contentDescription = "الإضافات", tint = colors.ink)
            }
            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Rounded.Settings, contentDescription = "الإعدادات", tint = colors.ink)
            }
        }
    }
}

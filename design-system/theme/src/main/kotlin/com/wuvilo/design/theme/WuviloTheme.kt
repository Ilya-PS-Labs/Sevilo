package com.wuvilo.design.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection

@Immutable
data class WuviloColorPalette(
    val bg: Color = Color(0xFF0D0C0B),
    val surface: Color = Color(0xFF151417),
    val surface2: Color = Color(0xFF1D1B20),
    val ink: Color = Color(0xFFF2EEE8),
    val ink2: Color = Color(0xFFA6A09A),
    val ink3: Color = Color(0x6BF2EEE8),
    val line: Color = Color(0x17F2EEE8),
    val accent: Color = Color(0xFFCE5CAA),
    val ok: Color = Color(0xFF58C89B),
    val danger: Color = Color(0xFFE06C75),
    val warning: Color = Color(0xFFE5A95D),
)

val LocalWuviloColors = staticCompositionLocalOf { WuviloColorPalette() }

fun parseAccentColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color(0xFFCE5CAA)
}

@Composable
fun WuviloTheme(
    accentHex: String = "#CE5CAA",
    isRtl: Boolean = true,
    content: @Composable () -> Unit,
) {
    val accent = parseAccentColor(accentHex)
    val palette = WuviloColorPalette(accent = accent)
    val materialScheme = darkColorScheme(
        primary = accent,
        onPrimary = Color(0xFF0D0C0B),
        background = palette.bg,
        onBackground = palette.ink,
        surface = palette.surface,
        onSurface = palette.ink,
        surfaceVariant = palette.surface2,
        onSurfaceVariant = palette.ink2,
        error = palette.danger,
        outline = palette.line,
    )

    val layoutDir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalWuviloColors provides palette,
        LocalLayoutDirection provides layoutDir,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            content = content,
        )
    }
}

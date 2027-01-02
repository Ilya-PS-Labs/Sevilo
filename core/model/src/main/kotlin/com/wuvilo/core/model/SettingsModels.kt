package com.wuvilo.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class BarLayout(val id: String, val labelAr: String) {
    VERTICAL("vertical", "عمودي"),
    COMPACT("compact", "مدمج"),
    ISLAND("island", "جزيرة"),
}

@Serializable
enum class BarMaterial(val id: String, val labelAr: String) {
    GLASS("glass", "زجاجي"),
    FROSTED("frosted", "ضبابي"),
    TRANSPARENT("transparent", "شفاف"),
    SOLID("solid", "داكن صلب"),
}

@Serializable
enum class BarPosition(val id: String, val labelAr: String) {
    BOTTOM("bottom", "الأسفل"),
    TOP("top", "الأعلى"),
}

@Serializable
enum class TrackingProtectionLevel(val labelAr: String) {
    STANDARD("قياسي"),
    STRICT("صارم"),
    CUSTOM("مخصص"),
}

@Serializable
enum class WuviloFontFamily(val id: String, val labelAr: String) {
    IBM_PLEX_ARABIC("ibm", "IBM Plex Sans Arabic"),
    NOTO_SANS_ARABIC("noto", "Noto Sans Arabic"),
    CLASSIC_NASKH("naskh", "نسخ كلاسيكي"),
    SYSTEM("system", "النظام"),
    TAHOMA("tahoma", "Tahoma"),
}

@Serializable
data class LayoutTransform(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
)

@Serializable
data class HomeCustomization(
    val showLogo: Boolean = true,
    val showClock: Boolean = true,
    val showDate: Boolean = true,
    val showGreeting: Boolean = true,
    val clock24Hour: Boolean = false,
    val arabicDigits: Boolean = true,
    val autoTime: Boolean = true,
    val clockFont: WuviloFontFamily = WuviloFontFamily.IBM_PLEX_ARABIC,
    val dateFont: WuviloFontFamily = WuviloFontFamily.IBM_PLEX_ARABIC,
    val customGreeting: String = "",
    val wallpaperUri: String? = null,
    val wallpaperDim: Float = 0.25f,
    val logoTransform: LayoutTransform = LayoutTransform(),
    val clockTransform: LayoutTransform = LayoutTransform(),
    val dateTransform: LayoutTransform = LayoutTransform(),
    val greetingTransform: LayoutTransform = LayoutTransform(),
)

@Serializable
data class PrivacySettings(
    val protectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT,
    val httpsOnly: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val sendDoNotTrack: Boolean = true,
    val resistFingerprinting: Boolean = true,
    val safeBrowsingEnabled: Boolean = true,
    val blockAdsEnabled: Boolean = true,
)

@Serializable
data class AccessibilitySettings(
    val textZoomPercent: Int = 100,
    val boldText: Boolean = false,
    val highContrast: Boolean = false,
    val reduceMotion: Boolean = false,
)

@Serializable
data class TabHibernationSettings(
    val enabled: Boolean = true,
    val timeoutMinutes: Int = 30,
    val keepPinnedAwake: Boolean = true,
    val keepAudioAwake: Boolean = true,
)

@Serializable
data class WuviloSettings(
    val onboardingCompleted: Boolean = false,
    val defaultSearchEngineId: String = "duckduckgo",
    val activeSpaceId: String = SpaceType.HOME.id,
    val accentHex: String = "#CE5CAA",
    val languageCode: String = "ar",
    val barLayout: BarLayout = BarLayout.ISLAND,
    val barMaterial: BarMaterial = BarMaterial.GLASS,
    val barPosition: BarPosition = BarPosition.BOTTOM,
    val sidebarMaterial: BarMaterial = BarMaterial.GLASS,
    val home: HomeCustomization = HomeCustomization(),
    val privacy: PrivacySettings = PrivacySettings(),
    val accessibility: AccessibilitySettings = AccessibilitySettings(),
    val hibernation: TabHibernationSettings = TabHibernationSettings(),
    val ambientSoundEnabled: Boolean = false,
    val ambientVolume: Float = 0.4f,
    val ambientSleepMinutes: Int = 0,
) {
    companion object {
        val ACCENT_SWATCHES: List<Pair<String, String>> = listOf(
            "#CE5CAA" to "وردي أرجواني",
            "#6EA8FE" to "أزرق هادئ",
            "#58C89B" to "نعناعي",
            "#E5A95D" to "كهرماني",
            "#9B87F5" to "بنفسجي غسقي",
            "#E06C75" to "مرجاني",
        )
    }
}

package app.vellum.reader.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class AppThemeMode(val displayName: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    WARM_PAPER("Warm Paper"),
    SEPIA("Sepia"),
    DARK("Dark"),
    AMOLED("AMOLED"),
}

@Serializable
enum class AccentPalette(val displayName: String, val primaryHex: Long, val secondaryHex: Long) {
    TERRACOTTA("Terracotta", 0xFFB8543A, 0xFF8C6239),
    FOREST("Forest", 0xFF3A5F4B, 0xFF6B7F5C),
    INK("Ink Slate", 0xFF354A66, 0xFF5A6D84),
    OCHRE("Ochre", 0xFF9C6D24, 0xFF7B5B3A),
    PLUM("Plum", 0xFF6D4258, 0xFF845A6D),
}

@Serializable
enum class ReaderThemePreset(
    val displayName: String,
    val backgroundHex: Long,
    val textHex: Long,
    val secondaryTextHex: Long,
    val surfaceHex: Long,
    val isDark: Boolean,
) {
    LIGHT("Light", 0xFFFFFFFF, 0xFF1F1D1A, 0xFF6B655D, 0xFFF4F1EC, false),
    WARM_WHITE("Warm White", 0xFFFAF7F2, 0xFF24201B, 0xFF6E655A, 0xFFF0EBE1, false),
    CREAM("Cream", 0xFFF6EFE0, 0xFF2B241C, 0xFF756756, 0xFFECE2CC, false),
    SEPIA("Sepia", 0xFFEFE2C6, 0xFF352818, 0xFF765E42, 0xFFE5D5B2, false),
    DARK("Dark", 0xFF1E1D1B, 0xFFDAD4C9, 0xFF9A9286, 0xFF282623, true),
    AMOLED("AMOLED", 0xFF000000, 0xFFCCC6BA, 0xFF8A8378, 0xFF141312, true),
    CUSTOM("Custom", 0xFFF6EFE0, 0xFF2B241C, 0xFF756756, 0xFFECE2CC, false),
}

@Serializable
enum class ReaderFontFamily(val displayName: String, val cssName: String, val isSerif: Boolean) {
    PUBLISHER("Publisher Default", "", true),
    LITERATA("Literata", "Literata", true),
    LORA("Lora", "Lora", true),
    EB_GARAMOND("EB Garamond", "EB Garamond", true),
    ATKINSON_HYPERLEGIBLE("Atkinson Hyperlegible", "Atkinson Hyperlegible", false),
    INTER("Inter", "Inter", false),
    SOURCE_SANS("Source Sans 3", "Source Sans 3", false),
    SYSTEM_SERIF("System Serif", "serif", true),
    SYSTEM_SANS("System Sans", "sans-serif", false),
    CUSTOM("Custom Font", "Custom", true),
}

@Serializable
enum class ReaderTextAlign(val displayName: String) {
    START("Left"),
    JUSTIFY("Justify"),
    CENTER("Center"),
    RIGHT("Right"),
}

@Serializable
enum class ReadingMode(val displayName: String) {
    PAGINATED("Paginated"),
    SCROLL("Scroll"),
}

@Serializable
enum class PageTransition(val displayName: String) {
    INSTANT("Instant"),
    FADE("Fade"),
    SLIDE("Slide"),
    PAGE_TURN("Page Turn"),
}

@Serializable
enum class OrientationLock(val displayName: String) {
    AUTO("Auto"),
    PORTRAIT("Portrait"),
    LANDSCAPE("Landscape"),
}

@Serializable
data class CustomFont(
    val id: String,
    val name: String,
    val filePath: String,
    val addedAtEpochMs: Long,
)

@Serializable
data class ReaderPreferences(
    val themePreset: ReaderThemePreset = ReaderThemePreset.WARM_WHITE,
    val customBackgroundHex: Long = 0xFFF6EFE0,
    val customTextHex: Long = 0xFF2B241C,
    val fontFamily: ReaderFontFamily = ReaderFontFamily.LITERATA,
    val customFontId: String? = null,
    val fontSizeMultiplier: Float = 1.0f,       // 0.65 .. 2.2
    val fontWeight: Int = 400,                    // 300 .. 700
    val lineHeight: Float = 1.55f,                // 1.1 .. 2.4
    val paragraphSpacing: Float = 0.75f,          // 0.0 .. 2.0 em
    val letterSpacing: Float = 0.0f,              // -0.05 .. 0.3 em
    val wordSpacing: Float = 0.0f,                // 0.0 .. 0.5 em
    val paragraphIndent: Float = 0.0f,            // 0.0 .. 2.5 em
    val textAlign: ReaderTextAlign = ReaderTextAlign.START,
    val hyphenation: Boolean = true,
    val pageMarginsHorizontal: Float = 1.25f,     // 0.5 .. 3.0 factor
    val pageMarginsVertical: Float = 1.0f,        // 0.5 .. 2.5 factor
    val contentWidthRatio: Float = 1.0f,          // 0.6 .. 1.0
    val overridePublisherStyles: Boolean = true,
    val readingMode: ReadingMode = ReadingMode.PAGINATED,
    val pageTransition: PageTransition = PageTransition.SLIDE,
    val orientationLock: OrientationLock = OrientationLock.AUTO,
    val brightness: Float = -1f,                  // -1 = follow system, 0.05 .. 1.0
    val keepScreenAwake: Boolean = true,
    val fullScreen: Boolean = true,
    val showHeader: Boolean = true,
    val showFooter: Boolean = true,
    val showChapterTitle: Boolean = true,
    val showClock: Boolean = false,
    val showProgressPercentage: Boolean = true,
    val showPageNumber: Boolean = true,
    val tapZonesEnabled: Boolean = true,
    val volumeKeyNavigation: Boolean = false,
    val ttsSpeed: Float = 1.0f,
    val ttsPitch: Float = 1.0f,
    val ttsVoiceName: String? = null,
    val hasBookOverride: Boolean = false,
) {
    val effectiveBackgroundHex: Long
        get() = if (themePreset == ReaderThemePreset.CUSTOM) customBackgroundHex else themePreset.backgroundHex

    val effectiveTextHex: Long
        get() = if (themePreset == ReaderThemePreset.CUSTOM) customTextHex else themePreset.textHex

    val effectiveIsDark: Boolean
        get() = when (themePreset) {
            ReaderThemePreset.CUSTOM -> {
                val r = ((customBackgroundHex shr 16) and 0xFF) / 255.0
                val g = ((customBackgroundHex shr 8) and 0xFF) / 255.0
                val b = (customBackgroundHex and 0xFF) / 255.0
                (0.299 * r + 0.587 * g + 0.114 * b) < 0.5
            }
            else -> themePreset.isDark
        }
}

@Serializable
data class AppSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val accentPalette: AccentPalette = AccentPalette.TERRACOTTA,
    val useDynamicColor: Boolean = false,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.COMFORTABLE_GRID,
    val librarySortOption: BookSortOption = BookSortOption.RECENTLY_OPENED,
    val librarySortAscending: Boolean = false,
    val reducedMotion: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val readingReminderEnabled: Boolean = false,
    val readingReminderHour: Int = 21,
    val readingReminderMinute: Int = 0,
    val watchedFolderUri: String? = null,
    val dictionaryOnlineEnabled: Boolean = false,
    val translationOnlineEnabled: Boolean = false,
    val autoDeleteTempFiles: Boolean = true,
    val lastBackupEpochMs: Long? = null,
)

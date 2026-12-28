package app.vellum.reader.feature.reader

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.vellum.reader.core.designsystem.VellumDivider
import app.vellum.reader.core.designsystem.VellumFilterChip
import app.vellum.reader.core.designsystem.VellumSliderRow
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.designsystem.toComposeFontFamily
import app.vellum.reader.core.model.CustomFont
import app.vellum.reader.core.model.OrientationLock
import app.vellum.reader.core.model.PageTransition
import app.vellum.reader.core.model.ReaderFontFamily
import app.vellum.reader.core.model.ReaderPreferences
import app.vellum.reader.core.model.ReaderTextAlign
import app.vellum.reader.core.model.ReaderThemePreset
import app.vellum.reader.core.model.ReadingMode
import kotlin.math.roundToInt

/**
 * Premium Reading Settings bottom sheet featuring a real-time prose preview
 * updating instantaneously as users tune theme, typography, spacing, and page layout.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReadingSettingsSheet(
    preferences: ReaderPreferences,
    applyToBookOnly: Boolean,
    customFonts: List<CustomFont>,
    onToggleApplyToBook: (Boolean) -> Unit,
    onUpdatePreferences: ((ReaderPreferences) -> ReaderPreferences) -> Unit,
    onImportCustomFont: (android.net.Uri) -> Unit,
    onResetToDefault: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VellumTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
    ) {
        ReadingSettingsContent(
            preferences = preferences,
            applyToBookOnly = applyToBookOnly,
            customFonts = customFonts,
            onToggleApplyToBook = onToggleApplyToBook,
            onUpdatePreferences = onUpdatePreferences,
            onImportCustomFont = onImportCustomFont,
            onResetToDefault = onResetToDefault,
        )
    }
}

@Composable
fun ReadingSettingsContent(
    preferences: ReaderPreferences,
    applyToBookOnly: Boolean,
    customFonts: List<CustomFont>,
    onToggleApplyToBook: (Boolean) -> Unit,
    onUpdatePreferences: ((ReaderPreferences) -> ReaderPreferences) -> Unit,
    onImportCustomFont: (android.net.Uri) -> Unit,
    onResetToDefault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) onImportCustomFont(uri) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
    ) {
        // Header + Per-Book / Reset
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Appearance",
                style = VellumTheme.typography.bookTitle.copy(fontSize = 19.sp),
                color = colors.textPrimary,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (applyToBookOnly) "This book" else "All books",
                    style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                    color = if (applyToBookOnly) colors.accent else colors.textSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (applyToBookOnly) colors.accentContainer else colors.surfaceElevated)
                        .clickable { onToggleApplyToBook(!applyToBookOnly) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
                TextButton(onClick = onResetToDefault) {
                    Icon(Icons.Outlined.Refresh, null, tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", style = VellumTheme.typography.metadata, color = colors.textSecondary)
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Live Reading Preview Card
        LiveTypographyPreview(
            preferences = preferences,
            modifier = Modifier.padding(horizontal = 20.dp),
        )

        Spacer(Modifier.height(14.dp))

        // Segmented Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(colors.surfaceElevated)
                .padding(4.dp),
        ) {
            listOf("Theme", "Typography", "Layout").forEachIndexed { idx, label ->
                val active = selectedTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(7.dp))
                        .background(if (active) colors.surface else Color.Transparent)
                        .clickable { selectedTab = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = VellumTheme.typography.metadata.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (active) colors.textPrimary else colors.textSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        VellumDivider()

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (selectedTab) {
                0 -> ThemeTabContent(preferences, onUpdatePreferences)
                1 -> TypographyTabContent(preferences, customFonts, onUpdatePreferences) {
                    fontPicker.launch(arrayOf("font/ttf", "font/otf", "application/octet-stream"))
                }
                2 -> LayoutTabContent(preferences, onUpdatePreferences)
            }
        }
    }
}

@Composable
private fun LiveTypographyPreview(
    preferences: ReaderPreferences,
    modifier: Modifier = Modifier,
) {
    val bg = Color(preferences.effectiveBackgroundHex)
    val fg = Color(preferences.effectiveTextHex)
    val family = preferences.fontFamily.toComposeFontFamily()
    val weight = when {
        preferences.fontWeight >= 700 -> FontWeight.Bold
        preferences.fontWeight >= 600 -> FontWeight.SemiBold
        preferences.fontWeight >= 500 -> FontWeight.Medium
        else -> FontWeight.Normal
    }
    val align = when (preferences.textAlign) {
        ReaderTextAlign.START -> TextAlign.Start
        ReaderTextAlign.JUSTIFY -> TextAlign.Justify
        ReaderTextAlign.CENTER -> TextAlign.Center
        ReaderTextAlign.RIGHT -> TextAlign.End
    }
    val scaledSp = (14.5f * preferences.fontSizeMultiplier).coerceIn(11f, 22f)
    val sidePad = (preferences.pageMarginsHorizontal * 12f).dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(0.75.dp, VellumTheme.colors.divider, RoundedCornerShape(10.dp))
            .padding(horizontal = sidePad, vertical = 14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy((preferences.paragraphSpacing * 8f).dp)) {
            Text(
                text = "“A room without books is like a body without a soul, and every page holds a quiet universe waiting to be entered.”",
                color = fg,
                textAlign = align,
                maxLines = 3,
                style = VellumTheme.typography.readingContent.copy(
                    fontFamily = family,
                    fontWeight = weight,
                    fontSize = scaledSp.sp,
                    lineHeight = (scaledSp * preferences.lineHeight).sp,
                    letterSpacing = preferences.letterSpacing.em,
                ),
            )
            Text(
                text = "${preferences.themePreset.displayName} · ${preferences.fontFamily.displayName} · ${(preferences.fontSizeMultiplier * 100).roundToInt()}%",
                style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp),
                color = fg.copy(alpha = 0.56f),
            )
        }
    }
}

@Composable
private fun ThemeTabContent(
    preferences: ReaderPreferences,
    onUpdate: ((ReaderPreferences) -> ReaderPreferences) -> Unit,
) {
    val colors = VellumTheme.colors
    Text("Reading Paper", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(ReaderThemePreset.entries.filter { it != ReaderThemePreset.CUSTOM }) { preset ->
            val selected = preferences.themePreset == preset
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(width = 58.dp, height = 46.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(preset.backgroundHex))
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) colors.accent else colors.divider,
                            shape = RoundedCornerShape(8.dp),
                        )
                        .clickable { onUpdate { it.copy(themePreset = preset) } },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Aa",
                        style = VellumTheme.typography.bookTitleCompact.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(preset.textHex),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = preset.displayName,
                    style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp),
                    color = if (selected) colors.accent else colors.textSecondary,
                )
            }
        }
    }

    // Custom Paper Preset Swatches
    Text("Custom Tint Pair", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
    val customPairs = listOf(
        Triple("Sage Dusk", 0xFFE6ECE4L, 0xFF222E24L),
        Triple("Rose Vellum", 0xFFF5ECEBL, 0xFF332122L),
        Triple("Midnight Ink", 0xFF131A26L, 0xFFD0D8E4L),
        Triple("Deep Forest", 0xFF141F1AL, 0xFFCFE0D5L),
    )
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(customPairs) { (label, bg, fg) ->
            val active = preferences.themePreset == ReaderThemePreset.CUSTOM && preferences.customBackgroundHex == bg
            Surface(
                onClick = {
                    onUpdate {
                        it.copy(
                            themePreset = ReaderThemePreset.CUSTOM,
                            customBackgroundHex = bg,
                            customTextHex = fg,
                        )
                    }
                },
                shape = RoundedCornerShape(8.dp),
                color = Color(bg),
                modifier = Modifier.border(if (active) 2.dp else 1.dp, if (active) colors.accent else colors.divider, RoundedCornerShape(8.dp)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(label, style = VellumTheme.typography.caption.copy(fontWeight = FontWeight.Medium), color = Color(fg))
                    if (active) Icon(Icons.Outlined.Check, null, tint = Color(fg), modifier = Modifier.size(14.dp))
                }
            }
        }
    }

    VellumSliderRow(
        label = "Screen Brightness",
        valueText = if (preferences.brightness < 0f) "System" else "${(preferences.brightness * 100).roundToInt()}%",
        value = if (preferences.brightness < 0f) 0.5f else preferences.brightness,
        onValueChange = { v -> onUpdate { it.copy(brightness = v) } },
        valueRange = 0.05f..1.0f,
    )
    if (preferences.brightness >= 0f) {
        TextButton(onClick = { onUpdate { it.copy(brightness = -1f) } }) {
            Text("Use system brightness", style = VellumTheme.typography.metadata, color = colors.accent)
        }
    }

    InlineSwitchRow(
        label = "Keep screen awake while reading",
        checked = preferences.keepScreenAwake,
        onCheckedChange = { c -> onUpdate { it.copy(keepScreenAwake = c) } },
    )
    InlineSwitchRow(
        label = "Full-screen immersive mode",
        checked = preferences.fullScreen,
        onCheckedChange = { c -> onUpdate { it.copy(fullScreen = c) } },
    )
}

@Composable
private fun TypographyTabContent(
    preferences: ReaderPreferences,
    customFonts: List<CustomFont>,
    onUpdate: ((ReaderPreferences) -> ReaderPreferences) -> Unit,
    onImportFont: () -> Unit,
) {
    val colors = VellumTheme.colors
    Text("Typeface", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ReaderFontFamily.entries.filter { it != ReaderFontFamily.CUSTOM }) { fam ->
            VellumFilterChip(
                label = fam.displayName,
                selected = preferences.fontFamily == fam,
                onClick = { onUpdate { it.copy(fontFamily = fam) } },
            )
        }
        items(customFonts, key = { it.id }) { cf ->
            VellumFilterChip(
                label = cf.name,
                selected = preferences.fontFamily == ReaderFontFamily.CUSTOM && preferences.customFontId == cf.id,
                onClick = { onUpdate { it.copy(fontFamily = ReaderFontFamily.CUSTOM, customFontId = cf.id) } },
            )
        }
        item {
            Surface(
                onClick = onImportFont,
                shape = RoundedCornerShape(8.dp),
                color = colors.surfaceElevated,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(Icons.Outlined.Add, null, tint = colors.accent, modifier = Modifier.size(16.dp))
                    Text("Import font", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
                }
            }
        }
    }

    VellumSliderRow(
        label = "Font Size",
        valueText = "${(preferences.fontSizeMultiplier * 100).roundToInt()}%",
        value = preferences.fontSizeMultiplier,
        onValueChange = { v -> onUpdate { it.copy(fontSizeMultiplier = v) } },
        valueRange = 0.65f..2.2f,
    )
    VellumSliderRow(
        label = "Font Weight",
        valueText = "${preferences.fontWeight}",
        value = preferences.fontWeight.toFloat(),
        onValueChange = { v -> onUpdate { it.copy(fontWeight = (v / 100f).roundToInt() * 100) } },
        valueRange = 300f..700f,
        steps = 3,
    )
    VellumSliderRow(
        label = "Line Height",
        valueText = String.format("%.2f", preferences.lineHeight),
        value = preferences.lineHeight,
        onValueChange = { v -> onUpdate { it.copy(lineHeight = v) } },
        valueRange = 1.1f..2.4f,
    )
    VellumSliderRow(
        label = "Paragraph Spacing",
        valueText = String.format("%.2f em", preferences.paragraphSpacing),
        value = preferences.paragraphSpacing,
        onValueChange = { v -> onUpdate { it.copy(paragraphSpacing = v) } },
        valueRange = 0.0f..2.0f,
    )
    VellumSliderRow(
        label = "Letter Spacing",
        valueText = String.format("%.2f em", preferences.letterSpacing),
        value = preferences.letterSpacing,
        onValueChange = { v -> onUpdate { it.copy(letterSpacing = v) } },
        valueRange = -0.05f..0.25f,
    )
    VellumSliderRow(
        label = "Word Spacing",
        valueText = String.format("%.2f em", preferences.wordSpacing),
        value = preferences.wordSpacing,
        onValueChange = { v -> onUpdate { it.copy(wordSpacing = v) } },
        valueRange = 0.0f..0.5f,
    )
    VellumSliderRow(
        label = "First-Line Indent",
        valueText = String.format("%.1f em", preferences.paragraphIndent),
        value = preferences.paragraphIndent,
        onValueChange = { v -> onUpdate { it.copy(paragraphIndent = v) } },
        valueRange = 0.0f..2.5f,
    )

    Text("Alignment", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReaderTextAlign.entries.forEach { align ->
            VellumFilterChip(
                label = align.displayName,
                selected = preferences.textAlign == align,
                onClick = { onUpdate { it.copy(textAlign = align) } },
                modifier = Modifier.weight(1f),
            )
        }
    }

    InlineSwitchRow(
        label = "Hyphenation",
        checked = preferences.hyphenation,
        onCheckedChange = { c -> onUpdate { it.copy(hyphenation = c) } },
    )
    InlineSwitchRow(
        label = "Override publisher styles",
        checked = preferences.overridePublisherStyles,
        onCheckedChange = { c -> onUpdate { it.copy(overridePublisherStyles = c) } },
    )
}

@Composable
private fun LayoutTabContent(
    preferences: ReaderPreferences,
    onUpdate: ((ReaderPreferences) -> ReaderPreferences) -> Unit,
) {
    val colors = VellumTheme.colors
    Text("Reading Mode", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReadingMode.entries.forEach { mode ->
            VellumFilterChip(
                label = mode.displayName,
                selected = preferences.readingMode == mode,
                onClick = { onUpdate { it.copy(readingMode = mode) } },
                modifier = Modifier.weight(1f),
            )
        }
    }

    Text("Page Transition", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(PageTransition.entries) { tr ->
            VellumFilterChip(
                label = tr.displayName,
                selected = preferences.pageTransition == tr,
                onClick = { onUpdate { it.copy(pageTransition = tr) } },
            )
        }
    }

    VellumSliderRow(
        label = "Horizontal Margins",
        valueText = String.format("%.1f×", preferences.pageMarginsHorizontal),
        value = preferences.pageMarginsHorizontal,
        onValueChange = { v -> onUpdate { it.copy(pageMarginsHorizontal = v) } },
        valueRange = 0.5f..3.0f,
    )
    VellumSliderRow(
        label = "Vertical Margins",
        valueText = String.format("%.1f×", preferences.pageMarginsVertical),
        value = preferences.pageMarginsVertical,
        onValueChange = { v -> onUpdate { it.copy(pageMarginsVertical = v) } },
        valueRange = 0.5f..2.5f,
    )
    VellumSliderRow(
        label = "Content Width",
        valueText = "${(preferences.contentWidthRatio * 100).roundToInt()}%",
        value = preferences.contentWidthRatio,
        onValueChange = { v -> onUpdate { it.copy(contentWidthRatio = v) } },
        valueRange = 0.65f..1.0f,
    )

    Text("Orientation Lock", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OrientationLock.entries.forEach { lock ->
            VellumFilterChip(
                label = lock.displayName,
                selected = preferences.orientationLock == lock,
                onClick = { onUpdate { it.copy(orientationLock = lock) } },
                modifier = Modifier.weight(1f),
            )
        }
    }

    VellumDivider()
    InlineSwitchRow("Show header bar", preferences.showHeader) { c -> onUpdate { it.copy(showHeader = c) } }
    InlineSwitchRow("Show footer progress", preferences.showFooter) { c -> onUpdate { it.copy(showFooter = c) } }
    InlineSwitchRow("Show chapter title", preferences.showChapterTitle) { c -> onUpdate { it.copy(showChapterTitle = c) } }
    InlineSwitchRow("Show clock", preferences.showClock) { c -> onUpdate { it.copy(showClock = c) } }
    InlineSwitchRow("Show progress percentage", preferences.showProgressPercentage) { c -> onUpdate { it.copy(showProgressPercentage = c) } }
    InlineSwitchRow("Show position indicator", preferences.showPageNumber) { c -> onUpdate { it.copy(showPageNumber = c) } }
    InlineSwitchRow("Tap left/right to turn pages", preferences.tapZonesEnabled) { c -> onUpdate { it.copy(tapZonesEnabled = c) } }
    InlineSwitchRow("Volume keys turn pages", preferences.volumeKeyNavigation) { c -> onUpdate { it.copy(volumeKeyNavigation = c) } }
}

@Composable
private fun InlineSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = VellumTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = VellumTheme.typography.bodyCompact, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colors.onPrimary,
                checkedTrackColor = colors.accent,
                uncheckedThumbColor = colors.textSecondary,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedBorderColor = Color.Transparent,
            ),
        )
    }
}

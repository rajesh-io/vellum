package app.vellum.reader.feature.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.designsystem.VellumDivider
import app.vellum.reader.core.designsystem.VellumFilterChip
import app.vellum.reader.core.designsystem.VellumPrimaryButton
import app.vellum.reader.core.designsystem.VellumSettingsRow
import app.vellum.reader.core.designsystem.VellumSpacing
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.designsystem.VellumToggleRow
import app.vellum.reader.core.model.AccentPalette
import app.vellum.reader.core.model.AppThemeMode
import app.vellum.reader.core.model.BackupPreview
import app.vellum.reader.core.model.ConflictStrategy
import app.vellum.reader.core.model.ReaderThemePreset

@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri -> if (uri != null) viewModel.exportBackup(uri) }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) viewModel.inspectBackup(uri) }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(Modifier.fillMaxSize()) {
        SettingsScreenContent(
            state = state,
            onSetThemeMode = viewModel::setThemeMode,
            onSetAccent = viewModel::setAccentPalette,
            onSetDynamicColor = viewModel::setDynamicColor,
            onSetReducedMotion = viewModel::setReducedMotion,
            onSetHaptics = viewModel::setHaptics,
            onSetOnlineDict = viewModel::setOnlineDictionary,
            onSetOnlineTranslate = viewModel::setOnlineTranslation,
            onSetReminder = viewModel::setReadingReminder,
            onSetDefaultReaderTheme = { preset ->
                viewModel.updateGlobalReaderPrefs { it.copy(themePreset = preset) }
            },
            onExportBackup = {
                exportLauncher.launch("vellum-backup-${FormatUtils.currentEpochDay()}.zip")
            },
            onRestoreBackup = {
                restoreLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
            },
        )
        SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
    }

    state.backupPreview?.let { preview ->
        BackupPreviewDialog(
            preview = preview,
            onDismiss = viewModel::dismissBackupPreview,
            onConfirm = { strategy, restorePrefs -> viewModel.confirmRestore(strategy, restorePrefs) },
        )
    }
}

@Composable
fun SettingsScreenContent(
    state: SettingsUiState,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSetAccent: (AccentPalette) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetReducedMotion: (Boolean) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onSetOnlineDict: (Boolean) -> Unit,
    onSetOnlineTranslate: (Boolean) -> Unit,
    onSetReminder: (Boolean) -> Unit,
    onSetDefaultReaderTheme: (ReaderThemePreset) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    var showPrivacy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Text(
            text = "Settings",
            style = VellumTheme.typography.displayHeading.copy(fontSize = 27.sp),
            color = colors.textPrimary,
            modifier = Modifier.padding(horizontal = VellumSpacing.screenHorizontal, vertical = 14.dp),
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                SectionOverline("APPEARANCE")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = VellumSpacing.screenHorizontal, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(AppThemeMode.entries) { mode ->
                        VellumFilterChip(
                            label = mode.displayName,
                            selected = state.settings.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Accent",
                    style = VellumTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
                    color = colors.textSecondary,
                    modifier = Modifier.padding(horizontal = VellumSpacing.screenHorizontal),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = VellumSpacing.screenHorizontal, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AccentPalette.entries.forEach { pal ->
                        val active = state.settings.accentPalette == pal && !state.settings.useDynamicColor
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(pal.primaryHex))
                                    .border(if (active) 2.5.dp else 0.dp, colors.textPrimary, CircleShape)
                                    .clickable {
                                        onSetDynamicColor(false)
                                        onSetAccent(pal)
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (active) Icon(Icons.Outlined.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(pal.displayName.substringBefore(" "), style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp), color = colors.textSecondary)
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    VellumToggleRow(
                        title = "Dynamic Color (Material You)",
                        subtitle = "Harmonize accents with your wallpaper",
                        leadingIcon = Icons.Outlined.Palette,
                        checked = state.settings.useDynamicColor,
                        onCheckedChange = onSetDynamicColor,
                    )
                }
                VellumDivider(Modifier.padding(vertical = 8.dp))
            }

            item {
                SectionOverline("DEFAULT READING PAPER")
                LazyRow(
                    contentPadding = PaddingValues(horizontal = VellumSpacing.screenHorizontal, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(ReaderThemePreset.entries.filter { it != ReaderThemePreset.CUSTOM }) { preset ->
                        VellumFilterChip(
                            label = preset.displayName,
                            selected = state.globalReaderPrefs.themePreset == preset,
                            onClick = { onSetDefaultReaderTheme(preset) },
                        )
                    }
                }
                VellumToggleRow(
                    title = "Reduced Motion",
                    subtitle = "Minimize animations and transitions",
                    checked = state.settings.reducedMotion,
                    onCheckedChange = onSetReducedMotion,
                )
                VellumToggleRow(
                    title = "Subtle Haptics",
                    subtitle = "Gentle feedback for bookmarks and page actions",
                    checked = state.settings.hapticsEnabled,
                    onCheckedChange = onSetHaptics,
                )
                VellumDivider(Modifier.padding(vertical = 8.dp))
            }

            item {
                SectionOverline("BACKUP & DATA OWNERSHIP")
                VellumSettingsRow(
                    title = "Export Local Backup (ZIP)",
                    subtitle = state.settings.lastBackupEpochMs?.let { "Last backup: ${FormatUtils.formatRelativeTime(it)}" }
                        ?: "Progress, bookmarks, highlights, notes, collections & stats",
                    leadingIcon = Icons.Outlined.Backup,
                    onClick = onExportBackup,
                )
                VellumSettingsRow(
                    title = "Restore Backup",
                    subtitle = "Preview contents and choose conflict rules before importing",
                    leadingIcon = Icons.Outlined.Restore,
                    onClick = onRestoreBackup,
                )
                VellumDivider(Modifier.padding(vertical = 8.dp))
            }

            item {
                SectionOverline("READING TOOLS & OFFLINE PRIVACY")
                VellumToggleRow(
                    title = "Daily Reading Reminder",
                    subtitle = "Optional gentle evening notification (${state.settings.readingReminderHour}:00)",
                    leadingIcon = Icons.Outlined.Notifications,
                    checked = state.settings.readingReminderEnabled,
                    onCheckedChange = onSetReminder,
                )
                VellumToggleRow(
                    title = "Online Dictionary Fallback",
                    subtitle = "Offline lexicon is always enabled. Toggle to allow optional web lookup.",
                    leadingIcon = Icons.Outlined.Translate,
                    checked = state.settings.dictionaryOnlineEnabled,
                    onCheckedChange = onSetOnlineDict,
                )
                VellumToggleRow(
                    title = "Online Translation Shortcut",
                    subtitle = "Allow opening selected passages in external browser translator",
                    checked = state.settings.translationOnlineEnabled,
                    onCheckedChange = onSetOnlineTranslate,
                )
                VellumDivider(Modifier.padding(vertical = 8.dp))
            }

            item {
                SectionOverline("ABOUT & TRUST")
                VellumSettingsRow(
                    title = "Privacy Policy",
                    subtitle = "No accounts, no ads, no analytics, offline-first",
                    leadingIcon = Icons.Outlined.PrivacyTip,
                    onClick = { showPrivacy = true },
                )
                VellumSettingsRow(
                    title = "Open-Source Licenses",
                    subtitle = "Readium Kotlin Toolkit, Jetpack Compose, OFL fonts",
                    leadingIcon = Icons.Outlined.Description,
                    onClick = { showLicenses = true },
                )
                VellumSettingsRow(
                    title = "About Vellum",
                    subtitle = "Version 1.0.0 · Local-first editorial reader",
                    leadingIcon = Icons.Outlined.Info,
                    onClick = { showAbout = true },
                )
            }
        }
    }

    if (showPrivacy) {
        InfoDialog(
            title = "Privacy First",
            body = "Vellum works completely offline without accounts, cloud servers, ads, or analytics SDKs.\n\n" +
                "• Your EPUB files are copied safely into private app storage; original user files are never modified.\n" +
                "• Reading progress, highlights, notes, vocabulary, and statistics never leave your device.\n" +
                "• External network requests only occur if you explicitly enable online dictionary fallback or tap Wikipedia/Translate links.\n" +
                "• Imported archives are checked for path traversal and unsafe sizes.",
            onDismiss = { showPrivacy = false },
        )
    }
    if (showLicenses) {
        InfoDialog(
            title = "Open-Source Licenses",
            body = "• Readium Kotlin Toolkit 3.1.2 (BSD-3-Clause)\n" +
                "• AndroidX Jetpack Compose, Room, Navigation, DataStore, WorkManager, Hilt (Apache 2.0)\n" +
                "• Coil 3 Image Loader (Apache 2.0)\n" +
                "• Kotlin Coroutines & Serialization (Apache 2.0)\n" +
                "• Bundled Typefaces: Literata, Lora, EB Garamond, Inter, Source Sans 3, Atkinson Hyperlegible (SIL Open Font License 1.1)",
            onDismiss = { showLicenses = false },
        )
    }
    if (showAbout) {
        InfoDialog(
            title = "Vellum",
            body = "Version 1.0.0\n\nA calm, editorial EPUB 2 & EPUB 3 reader built with Kotlin, Jetpack Compose, and Readium Kotlin Toolkit.\n\nDesigned around typography, comfort, privacy, and permanent ownership of your digital library.",
            onDismiss = { showAbout = false },
        )
    }
}

@Composable
private fun SectionOverline(text: String) {
    Text(
        text = text,
        style = VellumTheme.typography.overline,
        color = VellumTheme.colors.accent,
        modifier = Modifier.padding(start = VellumSpacing.screenHorizontal, end = VellumSpacing.screenHorizontal, top = 12.dp, bottom = 6.dp),
    )
}

@Composable
private fun BackupPreviewDialog(
    preview: BackupPreview,
    onDismiss: () -> Unit,
    onConfirm: (ConflictStrategy, Boolean) -> Unit,
) {
    val colors = VellumTheme.colors
    var strategy by remember { mutableStateOf(ConflictStrategy.MERGE_BY_LATEST) }
    var restorePrefs by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text("Restore Backup", style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(color = colors.surfaceElevated, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Created ${FormatUtils.formatDate(preview.manifest.createdAtEpochMs)}", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                        Text("${preview.manifest.bookCount} books · ${preview.manifest.collectionCount} collections · ${preview.manifest.highlightCount} highlights · ${preview.manifest.bookmarkCount} bookmarks · ${preview.manifest.noteCount} notes", style = VellumTheme.typography.caption, color = colors.textSecondary)
                        if (preview.conflictingBooks > 0) {
                            Text("${preview.conflictingBooks} matching books already in your library.", style = VellumTheme.typography.caption, color = colors.warning)
                        }
                    }
                }
                Text("Conflict Resolution", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
                ConflictStrategy.entries.forEach { option ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { strategy = option }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = strategy == option, onClick = { strategy = option })
                        Spacer(Modifier.width(4.dp))
                        Column {
                            Text(option.displayName, style = VellumTheme.typography.bodyCompact.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary)
                            Text(option.description, style = VellumTheme.typography.caption, color = colors.textSecondary)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { restorePrefs = !restorePrefs },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(checked = restorePrefs, onCheckedChange = { restorePrefs = it })
                    Spacer(Modifier.width(4.dp))
                    Text("Also restore theme & reading preferences", style = VellumTheme.typography.caption, color = colors.textPrimary)
                }
            }
        },
        confirmButton = {
            VellumPrimaryButton("Restore", onClick = { onConfirm(strategy, restorePrefs) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) } },
    )
}

@Composable
private fun InfoDialog(title: String, body: String, onDismiss: () -> Unit) {
    val colors = VellumTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(title, style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
        text = { Text(body, style = VellumTheme.typography.bodyCompact, color = colors.textSecondary, modifier = Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = colors.accent) } },
    )
}

package app.vellum.reader.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.vellum.reader.core.datastore.VellumPreferencesDataSource
import app.vellum.reader.core.epub.BackupManager
import app.vellum.reader.core.model.AccentPalette
import app.vellum.reader.core.model.AppSettings
import app.vellum.reader.core.model.AppThemeMode
import app.vellum.reader.core.model.BackupPreview
import app.vellum.reader.core.model.ConflictStrategy
import app.vellum.reader.core.model.ReaderPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val globalReaderPrefs: ReaderPreferences = ReaderPreferences(),
    val backupPreview: BackupPreview? = null,
    val message: String? = null,
    val isBusy: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val preferencesDataSource: VellumPreferencesDataSource,
    private val backupManager: BackupManager,
) : ViewModel() {

    private val backupPreview = MutableStateFlow<BackupPreview?>(null)
    private val message = MutableStateFlow<String?>(null)
    private val isBusy = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        preferencesDataSource.appSettings,
        preferencesDataSource.globalReaderPreferences,
        backupPreview,
        message,
        isBusy,
    ) { s, rp, bp, msg, busy ->
        SettingsUiState(s, rp, bp, msg, busy)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { preferencesDataSource.updateAppSettings { it.copy(themeMode = mode) } }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { preferencesDataSource.updateAppSettings { it.copy(accentPalette = palette) } }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { preferencesDataSource.updateAppSettings { it.copy(useDynamicColor = enabled) } }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { preferencesDataSource.updateAppSettings { it.copy(reducedMotion = enabled) } }
    }

    fun setHaptics(enabled: Boolean) {
        viewModelScope.launch { preferencesDataSource.updateAppSettings { it.copy(hapticsEnabled = enabled) } }
    }

    fun setOnlineDictionary(enabled: Boolean) {
        viewModelScope.launch { preferencesDataSource.updateAppSettings { it.copy(dictionaryOnlineEnabled = enabled) } }
    }

    fun setOnlineTranslation(enabled: Boolean) {
        viewModelScope.launch { preferencesDataSource.updateAppSettings { it.copy(translationOnlineEnabled = enabled) } }
    }

    fun setReadingReminder(enabled: Boolean, hour: Int = 21, minute: Int = 0) {
        viewModelScope.launch {
            preferencesDataSource.updateAppSettings {
                it.copy(readingReminderEnabled = enabled, readingReminderHour = hour, readingReminderMinute = minute)
            }
            if (enabled) ReadingReminderWorker.schedule(context, hour, minute)
            else ReadingReminderWorker.cancel(context)
        }
    }

    fun updateGlobalReaderPrefs(transform: (ReaderPreferences) -> ReaderPreferences) {
        viewModelScope.launch {
            preferencesDataSource.setGlobalReaderPreferences(transform(uiState.value.globalReaderPrefs))
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            val result = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    backupManager.exportBackup(out)
                } ?: Result.failure(IllegalStateException("Could not open destination file."))
            }.getOrElse { Result.failure(it) }

            isBusy.value = false
            result.onSuccess { manifest ->
                message.value = "Backup saved (${manifest.bookCount} books, ${manifest.highlightCount} highlights)"
            }.onFailure { err ->
                message.value = err.message ?: "Backup export failed."
            }
        }
    }

    fun inspectBackup(uri: Uri) {
        viewModelScope.launch {
            isBusy.value = true
            val result = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    backupManager.inspectBackup(input)
                } ?: Result.failure(IllegalStateException("Could not open backup file."))
            }.getOrElse { Result.failure(it) }

            isBusy.value = false
            result.onSuccess { preview ->
                backupPreview.value = preview
            }.onFailure { err ->
                message.value = err.message ?: "Could not inspect backup archive."
            }
        }
    }

    fun confirmRestore(strategy: ConflictStrategy, restorePrefs: Boolean) {
        val preview = backupPreview.value ?: return
        viewModelScope.launch {
            backupPreview.value = null
            isBusy.value = true
            backupManager.restoreBackup(preview.payload, strategy, restorePrefs)
                .onSuccess { summary ->
                    message.value = "Restored ${summary.highlightsRestored} highlights, ${summary.bookmarksRestored} bookmarks, ${summary.notesRestored} notes."
                }
                .onFailure { err ->
                    message.value = err.message ?: "Restore failed."
                }
            isBusy.value = false
        }
    }

    fun dismissBackupPreview() {
        backupPreview.value = null
    }

    fun clearMessage() {
        message.value = null
    }
}

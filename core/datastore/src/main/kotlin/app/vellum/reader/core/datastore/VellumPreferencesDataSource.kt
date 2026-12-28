package app.vellum.reader.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.vellum.reader.core.model.AppSettings
import app.vellum.reader.core.model.ReaderPreferences
import app.vellum.reader.core.model.ReadingGoals
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.vellumDataStore: DataStore<Preferences> by preferencesDataStore(name = "vellum_preferences")

@Singleton
class VellumPreferencesDataSource @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val APP_SETTINGS = stringPreferencesKey("app_settings_json")
        val GLOBAL_READER_PREFS = stringPreferencesKey("global_reader_prefs_json")
        val READING_GOALS = stringPreferencesKey("reading_goals_json")
        fun bookReaderPrefs(bookId: String) = stringPreferencesKey("book_reader_prefs_$bookId")
    }

    private val safeData: Flow<Preferences> = context.vellumDataStore.data.catch { error ->
        if (error is IOException) emit(emptyPreferences()) else throw error
    }

    val appSettings: Flow<AppSettings> = safeData.map { prefs ->
        prefs[Keys.APP_SETTINGS]?.let { raw ->
            runCatching { json.decodeFromString<AppSettings>(raw) }.getOrNull()
        } ?: AppSettings()
    }

    val globalReaderPreferences: Flow<ReaderPreferences> = safeData.map { prefs ->
        prefs[Keys.GLOBAL_READER_PREFS]?.let { raw ->
            runCatching { json.decodeFromString<ReaderPreferences>(raw) }.getOrNull()
        } ?: ReaderPreferences()
    }

    val readingGoals: Flow<ReadingGoals> = safeData.map { prefs ->
        prefs[Keys.READING_GOALS]?.let { raw ->
            runCatching { json.decodeFromString<ReadingGoals>(raw) }.getOrNull()
        } ?: ReadingGoals()
    }

    fun observeEffectiveReaderPreferences(bookId: String): Flow<ReaderPreferences> = safeData.map { prefs ->
        val bookRaw = prefs[Keys.bookReaderPrefs(bookId)]
        if (bookRaw != null) {
            runCatching { json.decodeFromString<ReaderPreferences>(bookRaw).copy(hasBookOverride = true) }.getOrNull()
                ?: decodeGlobal(prefs)
        } else {
            decodeGlobal(prefs).copy(hasBookOverride = false)
        }
    }

    private fun decodeGlobal(prefs: Preferences): ReaderPreferences =
        prefs[Keys.GLOBAL_READER_PREFS]?.let { raw ->
            runCatching { json.decodeFromString<ReaderPreferences>(raw) }.getOrNull()
        } ?: ReaderPreferences()

    suspend fun updateAppSettings(transform: (AppSettings) -> AppSettings) {
        context.vellumDataStore.edit { prefs ->
            val current = prefs[Keys.APP_SETTINGS]?.let {
                runCatching { json.decodeFromString<AppSettings>(it) }.getOrNull()
            } ?: AppSettings()
            prefs[Keys.APP_SETTINGS] = json.encodeToString(transform(current))
        }
    }

    suspend fun setAppSettings(settings: AppSettings) {
        context.vellumDataStore.edit { prefs ->
            prefs[Keys.APP_SETTINGS] = json.encodeToString(settings)
        }
    }

    suspend fun setGlobalReaderPreferences(readerPrefs: ReaderPreferences) {
        context.vellumDataStore.edit { prefs ->
            prefs[Keys.GLOBAL_READER_PREFS] = json.encodeToString(readerPrefs.copy(hasBookOverride = false))
        }
    }

    suspend fun setBookReaderPreferences(bookId: String, readerPrefs: ReaderPreferences) {
        context.vellumDataStore.edit { prefs ->
            prefs[Keys.bookReaderPrefs(bookId)] = json.encodeToString(readerPrefs.copy(hasBookOverride = true))
        }
    }

    suspend fun clearBookReaderPreferences(bookId: String) {
        context.vellumDataStore.edit { prefs ->
            prefs.remove(Keys.bookReaderPrefs(bookId))
        }
    }

    suspend fun setReadingGoals(goals: ReadingGoals) {
        context.vellumDataStore.edit { prefs ->
            prefs[Keys.READING_GOALS] = json.encodeToString(goals)
        }
    }

    suspend fun getAllPerBookOverrides(): Map<String, ReaderPreferences> {
        val prefs = safeData.first()
        val prefix = "book_reader_prefs_"
        return prefs.asMap().entries.mapNotNull { (key, value) ->
            if (key.name.startsWith(prefix) && value is String) {
                val bookId = key.name.removePrefix(prefix)
                runCatching { json.decodeFromString<ReaderPreferences>(value) }.getOrNull()?.let { bookId to it }
            } else null
        }.toMap()
    }
}

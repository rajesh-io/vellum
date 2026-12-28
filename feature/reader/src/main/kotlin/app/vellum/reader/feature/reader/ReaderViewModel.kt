package app.vellum.reader.feature.reader

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.database.AnnotationRepository
import app.vellum.reader.core.database.CustomFontRepository
import app.vellum.reader.core.database.LibraryRepository
import app.vellum.reader.core.database.StatisticsRepository
import app.vellum.reader.core.datastore.VellumPreferencesDataSource
import app.vellum.reader.core.epub.BackupManager
import app.vellum.reader.core.epub.DictionaryService
import app.vellum.reader.core.epub.EpubImportManager
import app.vellum.reader.core.epub.EpubReadingEngine
import app.vellum.reader.core.epub.PublicationHandle
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.Bookmark
import app.vellum.reader.core.model.CustomFont
import app.vellum.reader.core.model.DictionaryEntry
import app.vellum.reader.core.model.Highlight
import app.vellum.reader.core.model.HighlightColor
import app.vellum.reader.core.model.InBookSearchResult
import app.vellum.reader.core.model.Note
import app.vellum.reader.core.model.ReaderPreferences
import app.vellum.reader.core.model.ReadingSession
import app.vellum.reader.core.model.TocItem
import app.vellum.reader.core.model.VocabularyEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import javax.inject.Inject

enum class ReaderSheet {
    NONE,
    TOC,
    SEARCH,
    ANNOTATIONS,
    SETTINGS,
    DICTIONARY,
    TTS,
}

data class PendingSelection(
    val text: String,
    val locatorJson: String,
    val chapterTitle: String?,
    val chapterIndex: Int,
    val progress: Float,
)

data class ReaderUiState(
    val isLoading: Boolean = true,
    val error: String? = null,
    val book: Book? = null,
    val toc: List<TocItem> = emptyList(),
    val currentLocatorJson: String? = null,
    val currentChapterTitle: String? = null,
    val currentChapterIndex: Int = 0,
    val progress: Float = 0f,
    val currentPosition: Int = 0,
    val totalPositions: Int = 0,
    val controlsVisible: Boolean = false,
    val activeSheet: ReaderSheet = ReaderSheet.NONE,
    val applyToBookOnly: Boolean = false,
    val preferences: ReaderPreferences = ReaderPreferences(),
    val customFonts: List<CustomFont> = emptyList(),
    val bookmarks: List<Bookmark> = emptyList(),
    val highlights: List<Highlight> = emptyList(),
    val notes: List<Note> = emptyList(),
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<InBookSearchResult> = emptyList(),
    val activeSearchIndex: Int = -1,
    val pendingSelection: PendingSelection? = null,
    val dictionaryEntry: DictionaryEntry? = null,
    val isLookingUpWord: Boolean = false,
    val onlineDictionaryEnabled: Boolean = false,
    val onlineTranslationEnabled: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val isCurrentLocationBookmarked: Boolean = false,
    val message: String? = null,
    val chapterCompletionBanner: String? = null,
)

@HiltViewModel
class ReaderViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val annotationRepository: AnnotationRepository,
    private val statisticsRepository: StatisticsRepository,
    private val customFontRepository: CustomFontRepository,
    private val preferencesDataSource: VellumPreferencesDataSource,
    private val epubEngine: EpubReadingEngine,
    private val importManager: EpubImportManager,
    private val dictionaryService: DictionaryService,
    private val backupManager: BackupManager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReaderUiState())
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var activeBookId: String? = null
    private var publicationHandle: PublicationHandle? = null
    private var observeJobs: MutableList<Job> = mutableListOf()
    private var searchJob: Job? = null

    private var sessionStartedMs: Long = 0L
    private var sessionStartProgress: Float = 0f
    private var lastReportedChapterIndex: Int = -1

    fun loadBook(bookId: String, onHandleReady: ((PublicationHandle, Book) -> Unit)? = null) {
        if (activeBookId == bookId && publicationHandle != null) {
            _uiState.value.book?.let { b -> onHandleReady?.invoke(publicationHandle!!, b) }
            return
        }
        activeBookId = bookId
        observeJobs.forEach { it.cancel() }
        observeJobs.clear()
        _uiState.update { it.copy(isLoading = true, error = null) }

        viewModelScope.launch {
            val book = libraryRepository.getBook(bookId)
            if (book == null) {
                _uiState.update { it.copy(isLoading = false, error = "This book could not be found in your library.") }
                return@launch
            }
            val file = File(book.filePath)
            if (!file.exists()) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "The EPUB file is missing from storage. Please re-import it.",
                    )
                }
                return@launch
            }

            val handleRes = epubEngine.openPublicationHandle(book)
            if (handleRes.isFailure) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = FormatUtils.userFriendlyError(
                            handleRes.exceptionOrNull(),
                            "This EPUB file could not be opened. It may be damaged or use unsupported DRM.",
                        ),
                    )
                }
                return@launch
            }

            val handle = handleRes.getOrThrow()
            publicationHandle?.close()
            publicationHandle = handle

            libraryRepository.markOpened(bookId)
            sessionStartedMs = System.currentTimeMillis()
            sessionStartProgress = book.progress
            lastReportedChapterIndex = book.currentChapterIndex

            _uiState.update {
                it.copy(
                    isLoading = false,
                    book = book,
                    toc = handle.tableOfContents,
                    currentLocatorJson = book.currentLocatorJson,
                    currentChapterTitle = book.currentChapterTitle ?: handle.chapterTitleForIndex(book.currentChapterIndex),
                    currentChapterIndex = book.currentChapterIndex,
                    progress = book.progress,
                    currentPosition = book.currentPosition,
                    totalPositions = if (handle.totalPositions > 0) handle.totalPositions else book.totalPositions,
                )
            }

            observeJobs += launch {
                preferencesDataSource.observeEffectiveReaderPreferences(bookId).collect { prefs ->
                    _uiState.update {
                        it.copy(
                            preferences = prefs,
                            applyToBookOnly = prefs.hasBookOverride,
                        )
                    }
                }
            }
            observeJobs += launch {
                preferencesDataSource.appSettings.collect { settings ->
                    _uiState.update {
                        it.copy(
                            onlineDictionaryEnabled = settings.dictionaryOnlineEnabled,
                            onlineTranslationEnabled = settings.translationOnlineEnabled,
                            hapticsEnabled = settings.hapticsEnabled,
                        )
                    }
                }
            }
            observeJobs += launch {
                customFontRepository.observeCustomFonts().collect { fonts ->
                    _uiState.update { it.copy(customFonts = fonts) }
                }
            }
            observeJobs += launch {
                annotationRepository.observeBookmarksForBook(bookId).collect { bms ->
                    _uiState.update { state ->
                        val isBm = bms.any { kotlin.math.abs(it.progress - state.progress) < 0.008f }
                        state.copy(bookmarks = bms, isCurrentLocationBookmarked = isBm)
                    }
                }
            }
            observeJobs += launch {
                annotationRepository.observeHighlightsForBook(bookId).collect { hls ->
                    _uiState.update { it.copy(highlights = hls) }
                }
            }
            observeJobs += launch {
                annotationRepository.observeNotesForBook(bookId).collect { ns ->
                    _uiState.update { it.copy(notes = ns) }
                }
            }

            onHandleReady?.invoke(handle, book)
        }
    }

    fun getPublicationHandle(): PublicationHandle? = publicationHandle

    fun onLocatorChanged(
        locatorJson: String,
        chapterIndex: Int,
        chapterTitle: String?,
        progression: Float,
        position: Int,
    ) {
        val bid = activeBookId ?: return
        val resolvedTitle = chapterTitle ?: publicationHandle?.chapterTitleForIndex(chapterIndex)
        val clamped = progression.coerceIn(0f, 1f)

        val completedChapterBanner = if (lastReportedChapterIndex >= 0 && chapterIndex > lastReportedChapterIndex) {
            val prevName = publicationHandle?.chapterTitleForIndex(lastReportedChapterIndex) ?: "Chapter ${lastReportedChapterIndex + 1}"
            "Finished $prevName"
        } else null
        lastReportedChapterIndex = chapterIndex

        _uiState.update { state ->
            val isBm = state.bookmarks.any { kotlin.math.abs(it.progress - clamped) < 0.008f }
            state.copy(
                currentLocatorJson = locatorJson,
                currentChapterIndex = chapterIndex,
                currentChapterTitle = resolvedTitle,
                progress = clamped,
                currentPosition = position,
                isCurrentLocationBookmarked = isBm,
                chapterCompletionBanner = completedChapterBanner ?: state.chapterCompletionBanner,
            )
        }

        viewModelScope.launch {
            libraryRepository.updateProgress(
                bookId = bid,
                locatorJson = locatorJson,
                chapterTitle = resolvedTitle,
                chapterIndex = chapterIndex,
                progress = clamped,
                position = position,
                totalPositions = _uiState.value.totalPositions,
            )
        }
    }

    fun flushReadingSession() {
        val bid = activeBookId ?: return
        val now = System.currentTimeMillis()
        if (sessionStartedMs <= 0L) return
        val durationSec = ((now - sessionStartedMs) / 1000L).coerceAtLeast(0L)
        if (durationSec >= 5L) {
            val session = ReadingSession(
                id = UUID.randomUUID().toString(),
                bookId = bid,
                startedAtEpochMs = sessionStartedMs,
                endedAtEpochMs = now,
                durationSeconds = durationSec,
                startProgress = sessionStartProgress,
                endProgress = _uiState.value.progress,
                dayEpochDay = FormatUtils.currentEpochDay(),
            )
            sessionStartedMs = now
            sessionStartProgress = _uiState.value.progress
            viewModelScope.launch {
                statisticsRepository.recordSession(session)
                libraryRepository.addReadingTime(bid, durationSec)
            }
        }
    }

    fun resetSessionClock() {
        sessionStartedMs = System.currentTimeMillis()
        sessionStartProgress = _uiState.value.progress
    }

    fun toggleControls() {
        _uiState.update { it.copy(controlsVisible = !it.controlsVisible) }
    }

    fun hideControls() {
        _uiState.update { it.copy(controlsVisible = false) }
    }

    fun openSheet(sheet: ReaderSheet) {
        _uiState.update { it.copy(activeSheet = sheet, controlsVisible = if (sheet != ReaderSheet.NONE) true else it.controlsVisible) }
    }

    fun closeSheet() {
        _uiState.update { it.copy(activeSheet = ReaderSheet.NONE) }
    }

    fun dismissChapterBanner() {
        _uiState.update { it.copy(chapterCompletionBanner = null) }
    }

    fun setApplyToBookOnly(bookOnly: Boolean) {
        val bid = activeBookId ?: return
        _uiState.update { it.copy(applyToBookOnly = bookOnly) }
        viewModelScope.launch {
            if (bookOnly) {
                preferencesDataSource.setBookReaderPreferences(bid, _uiState.value.preferences)
            } else {
                preferencesDataSource.clearBookReaderPreferences(bid)
            }
        }
    }

    fun updatePreferences(transform: (ReaderPreferences) -> ReaderPreferences) {
        val bid = activeBookId ?: return
        val updated = transform(_uiState.value.preferences)
        _uiState.update { it.copy(preferences = updated) }
        viewModelScope.launch {
            if (_uiState.value.applyToBookOnly) {
                preferencesDataSource.setBookReaderPreferences(bid, updated)
            } else {
                preferencesDataSource.setGlobalReaderPreferences(updated)
            }
        }
    }

    fun resetPreferencesToDefault() {
        val bid = activeBookId ?: return
        val defaults = ReaderPreferences()
        _uiState.update { it.copy(preferences = defaults, applyToBookOnly = false, message = "Reading settings reset to default") }
        viewModelScope.launch {
            preferencesDataSource.clearBookReaderPreferences(bid)
            preferencesDataSource.setGlobalReaderPreferences(defaults)
        }
    }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            importManager.importCustomFont(uri).onSuccess { font ->
                _uiState.update { it.copy(message = "Imported font \"${font.name}\"") }
            }.onFailure { err ->
                _uiState.update { it.copy(message = err.message ?: "Could not import font") }
            }
        }
    }

    // Bookmarks
    fun toggleBookmarkAtCurrentLocation() {
        val state = _uiState.value
        val bid = activeBookId ?: return
        val existing = state.bookmarks.firstOrNull { kotlin.math.abs(it.progress - state.progress) < 0.008f }
        viewModelScope.launch {
            if (existing != null) {
                annotationRepository.deleteBookmark(existing.id)
                _uiState.update { it.copy(message = "Bookmark removed") }
            } else {
                val locJson = state.currentLocatorJson ?: publicationHandle?.locatorJsonForProgression(state.progress.toDouble()) ?: "{}"
                val title = state.currentChapterTitle ?: "Page ${state.progressPercent}%"
                annotationRepository.saveBookmark(
                    Bookmark(
                        id = UUID.randomUUID().toString(),
                        bookId = bid,
                        title = "$title (${(state.progress * 100).toInt()}%)",
                        locatorJson = locJson,
                        chapterTitle = state.currentChapterTitle,
                        chapterIndex = state.currentChapterIndex,
                        progress = state.progress,
                        createdAtEpochMs = System.currentTimeMillis(),
                    ),
                )
                _uiState.update { it.copy(message = "Bookmark saved") }
            }
        }
    }

    fun renameBookmark(id: String, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch { annotationRepository.renameBookmark(id, newTitle) }
    }

    fun deleteBookmark(id: String) {
        viewModelScope.launch { annotationRepository.deleteBookmark(id) }
    }

    // Selection, Highlights & Notes
    fun onTextSelected(selection: PendingSelection?) {
        _uiState.update { it.copy(pendingSelection = selection) }
    }

    fun createHighlight(color: HighlightColor, noteText: String? = null) {
        val sel = _uiState.value.pendingSelection ?: return
        val bid = activeBookId ?: return
        val now = System.currentTimeMillis()
        val hlId = UUID.randomUUID().toString()
        viewModelScope.launch {
            annotationRepository.saveHighlight(
                Highlight(
                    id = hlId,
                    bookId = bid,
                    text = sel.text,
                    color = color,
                    locatorJson = sel.locatorJson,
                    chapterTitle = sel.chapterTitle,
                    chapterIndex = sel.chapterIndex,
                    progress = sel.progress,
                    note = noteText?.trim()?.ifBlank { null },
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                ),
            )
            if (!noteText.isNullOrBlank()) {
                annotationRepository.saveNote(
                    Note(
                        id = UUID.randomUUID().toString(),
                        bookId = bid,
                        highlightId = hlId,
                        content = noteText.trim(),
                        quoteText = sel.text,
                        locatorJson = sel.locatorJson,
                        chapterTitle = sel.chapterTitle,
                        chapterIndex = sel.chapterIndex,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now,
                    ),
                )
            }
            _uiState.update { it.copy(pendingSelection = null, message = "Highlight saved") }
        }
    }

    fun updateHighlightColor(id: String, color: HighlightColor) {
        viewModelScope.launch { annotationRepository.updateHighlightColor(id, color) }
    }

    fun updateHighlightNote(id: String, note: String?) {
        viewModelScope.launch { annotationRepository.updateHighlightNote(id, note) }
    }

    fun deleteHighlight(id: String) {
        viewModelScope.launch { annotationRepository.deleteHighlight(id) }
    }

    fun saveNote(existingId: String?, title: String?, content: String, quoteText: String? = null) {
        val bid = activeBookId ?: return
        if (content.isBlank()) return
        val state = _uiState.value
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            annotationRepository.saveNote(
                Note(
                    id = existingId ?: UUID.randomUUID().toString(),
                    bookId = bid,
                    title = title?.trim()?.ifBlank { null },
                    content = content.trim(),
                    quoteText = quoteText,
                    locatorJson = state.currentLocatorJson,
                    chapterTitle = state.currentChapterTitle,
                    chapterIndex = state.currentChapterIndex,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                ),
            )
            _uiState.update { it.copy(message = "Note saved") }
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch { annotationRepository.deleteNote(id) }
    }

    // Search
    fun updateSearchQuery(q: String) {
        _uiState.update { it.copy(searchQuery = q) }
    }

    fun executeInBookSearch() {
        val book = _uiState.value.book ?: return
        val query = _uiState.value.searchQuery.trim()
        if (query.length < 2) return
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true, searchResults = emptyList(), activeSearchIndex = -1) }
            val results = epubEngine.searchText(File(book.filePath), query)
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchResults = results,
                    activeSearchIndex = if (results.isNotEmpty()) 0 else -1,
                )
            }
        }
    }

    fun stepSearchResult(delta: Int): InBookSearchResult? {
        val results = _uiState.value.searchResults
        if (results.isEmpty()) return null
        val cur = _uiState.value.activeSearchIndex.coerceAtLeast(0)
        val next = (cur + delta + results.size) % results.size
        _uiState.update { it.copy(activeSearchIndex = next) }
        return results[next]
    }

    fun selectSearchResult(index: Int) {
        _uiState.update { it.copy(activeSearchIndex = index) }
    }

    // Dictionary & Vocabulary
    fun lookupWord(word: String) {
        val firstWord = word.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        if (firstWord.isBlank()) return
        _uiState.update {
            it.copy(
                activeSheet = ReaderSheet.DICTIONARY,
                isLookingUpWord = true,
                dictionaryEntry = null,
            )
        }
        viewModelScope.launch {
            val entry = dictionaryService.lookup(firstWord, allowOnline = _uiState.value.onlineDictionaryEnabled)
            _uiState.update { it.copy(isLookingUpWord = false, dictionaryEntry = entry) }
        }
    }

    fun saveWordToVocabulary(entry: DictionaryEntry, contextSentence: String?) {
        val book = _uiState.value.book
        viewModelScope.launch {
            annotationRepository.saveVocabulary(
                VocabularyEntry(
                    id = UUID.randomUUID().toString(),
                    word = entry.word,
                    definition = entry.definitions.firstOrNull() ?: "Saved for review",
                    pronunciation = entry.phonetic,
                    contextSentence = contextSentence?.take(240),
                    bookId = book?.id,
                    bookTitle = book?.title,
                    createdAtEpochMs = System.currentTimeMillis(),
                ),
            )
            _uiState.update { it.copy(message = "\"${entry.word}\" saved to Vocabulary") }
        }
    }

    // TTS paragraphs loader
    suspend fun loadChapterParagraphs(chapterIndex: Int): List<String> {
        val book = _uiState.value.book ?: return emptyList()
        return epubEngine.extractReadableParagraphs(File(book.filePath), chapterIndex)
    }

    fun exportAnnotationsMarkdown(onReady: (String, String) -> Unit) {
        val book = _uiState.value.book ?: return
        viewModelScope.launch {
            val hls = annotationRepository.observeHighlightsForBook(book.id).first()
            val ns = annotationRepository.observeNotesForBook(book.id).first()
            onReady(book.title, backupManager.formatAnnotationsAsMarkdown(book, hls, ns))
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null) }
    }

    override fun onCleared() {
        flushReadingSession()
        publicationHandle?.close()
        publicationHandle = null
        super.onCleared()
    }

    private val ReaderUiState.progressPercent: Int
        get() = (progress * 100f).toInt()
}

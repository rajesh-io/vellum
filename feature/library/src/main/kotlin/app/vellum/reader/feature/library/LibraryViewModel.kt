package app.vellum.reader.feature.library

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.vellum.reader.core.database.AnnotationRepository
import app.vellum.reader.core.database.LibraryRepository
import app.vellum.reader.core.datastore.VellumPreferencesDataSource
import app.vellum.reader.core.epub.BackupManager
import app.vellum.reader.core.epub.EpubImportManager
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.BookCollection
import app.vellum.reader.core.model.BookMetadataUpdate
import app.vellum.reader.core.model.BookSortOption
import app.vellum.reader.core.model.ImportProgressState
import app.vellum.reader.core.model.LibraryViewMode
import app.vellum.reader.core.model.ReadingStatus
import app.vellum.reader.core.model.SmartShelf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LibraryUiState(
    val isLoading: Boolean = true,
    val allBooks: List<Book> = emptyList(),
    val filteredBooks: List<Book> = emptyList(),
    val continueReadingBook: Book? = null,
    val recentlyAddedBooks: List<Book> = emptyList(),
    val collections: List<BookCollection> = emptyList(),
    val selectedShelf: SmartShelf = SmartShelf.ALL,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val sortOption: BookSortOption = BookSortOption.RECENTLY_OPENED,
    val sortAscending: Boolean = false,
    val viewMode: LibraryViewMode = LibraryViewMode.COMFORTABLE_GRID,
    val importProgress: ImportProgressState = ImportProgressState(),
    val selectedBookForActions: Book? = null,
    val selectedBookForDetails: Book? = null,
    val collectionIdsForSelectedBook: Set<String> = emptySet(),
    val message: String? = null,
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val annotationRepository: AnnotationRepository,
    private val preferencesDataSource: VellumPreferencesDataSource,
    private val importManager: EpubImportManager,
    private val backupManager: BackupManager,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val isSearchActive = MutableStateFlow(false)
    private val selectedShelf = MutableStateFlow(SmartShelf.ALL)
    private val selectedBookForActions = MutableStateFlow<Book?>(null)
    private val selectedBookForDetails = MutableStateFlow<Book?>(null)
    private val message = MutableStateFlow<String?>(null)
    private val bookCollectionIds = MutableStateFlow<Set<String>>(emptySet())

    val uiState: StateFlow<LibraryUiState> = combine(
        libraryRepository.observeAllBooks(),
        libraryRepository.observeCollections(),
        preferencesDataSource.appSettings,
        importManager.progressState,
        combine(
            searchQuery,
            isSearchActive,
            selectedShelf,
            selectedBookForActions,
            selectedBookForDetails,
        ) { q, active, shelf, actionBook, detailBook ->
            Quint(q, active, shelf, actionBook, detailBook)
        },
        combine(message, bookCollectionIds) { msg, colIds -> msg to colIds },
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val books = args[0] as List<Book>
        @Suppress("UNCHECKED_CAST")
        val collections = args[1] as List<BookCollection>
        val settings = args[2] as app.vellum.reader.core.model.AppSettings
        val importState = args[3] as ImportProgressState
        val nav = args[4] as Quint
        @Suppress("UNCHECKED_CAST")
        val extra = args[5] as Pair<String?, Set<String>>

        val continueBook = books
            .filter { it.readingStatus == ReadingStatus.CURRENTLY_READING || (it.lastOpenedEpochMs != null && it.readingStatus != ReadingStatus.FINISHED) }
            .maxByOrNull { it.lastOpenedEpochMs ?: it.dateAddedEpochMs }
            ?: books.firstOrNull { it.progress > 0f && it.progress < 0.99f }

        val recentAdded = books.sortedByDescending { it.dateAddedEpochMs }.take(10)

        val shelfFiltered = when (nav.shelf) {
            SmartShelf.ALL -> books
            SmartShelf.CURRENTLY_READING -> books.filter { it.readingStatus == ReadingStatus.CURRENTLY_READING }
            SmartShelf.FINISHED -> books.filter { it.readingStatus == ReadingStatus.FINISHED }
            SmartShelf.WANT_TO_READ -> books.filter { it.readingStatus == ReadingStatus.WANT_TO_READ }
            SmartShelf.FAVORITES -> books.filter { it.isFavorite }
            SmartShelf.RECENTLY_ADDED -> books.sortedByDescending { it.dateAddedEpochMs }.take(20)
            SmartShelf.RECENTLY_OPENED -> books.filter { it.lastOpenedEpochMs != null }.sortedByDescending { it.lastOpenedEpochMs }
        }

        val q = nav.query.trim()
        val queryFiltered = if (q.isBlank()) {
            shelfFiltered
        } else {
            shelfFiltered.filter { b ->
                b.title.contains(q, ignoreCase = true) ||
                    b.displayAuthor.contains(q, ignoreCase = true) ||
                    b.fileName.contains(q, ignoreCase = true) ||
                    (b.series?.contains(q, ignoreCase = true) == true) ||
                    (b.publisher?.contains(q, ignoreCase = true) == true) ||
                    b.tags.any { it.contains(q, ignoreCase = true) }
            }
        }

        val sorted = sortBooks(queryFiltered, settings.librarySortOption, settings.librarySortAscending)

        LibraryUiState(
            isLoading = false,
            allBooks = books,
            filteredBooks = sorted,
            continueReadingBook = continueBook,
            recentlyAddedBooks = recentAdded,
            collections = collections,
            selectedShelf = nav.shelf,
            searchQuery = nav.query,
            isSearchActive = nav.searchActive,
            sortOption = settings.librarySortOption,
            sortAscending = settings.librarySortAscending,
            viewMode = settings.libraryViewMode,
            importProgress = importState,
            selectedBookForActions = nav.actionBook?.let { ab -> books.find { it.id == ab.id } },
            selectedBookForDetails = nav.detailBook?.let { db -> books.find { it.id == db.id } },
            collectionIdsForSelectedBook = extra.second,
            message = extra.first,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(isLoading = true),
    )

    private fun sortBooks(books: List<Book>, option: BookSortOption, asc: Boolean): List<Book> {
        val comparator: Comparator<Book> = when (option) {
            BookSortOption.RECENTLY_OPENED -> compareBy { it.lastOpenedEpochMs ?: it.dateAddedEpochMs }
            BookSortOption.RECENTLY_ADDED -> compareBy { it.dateAddedEpochMs }
            BookSortOption.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            BookSortOption.AUTHOR -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.displayAuthor }
            BookSortOption.PROGRESS -> compareBy { it.progress }
            BookSortOption.PUBLICATION_DATE -> compareBy { it.publicationDate.orEmpty() }
        }
        return if (asc) books.sortedWith(comparator) else books.sortedWith(comparator.reversed())
    }

    fun onSearchToggle(active: Boolean) {
        isSearchActive.value = active
        if (!active) searchQuery.value = ""
    }

    fun onSearchQueryChange(q: String) {
        searchQuery.value = q
    }

    fun onSelectShelf(shelf: SmartShelf) {
        selectedShelf.value = shelf
    }

    fun onSetSort(option: BookSortOption) {
        viewModelScope.launch {
            preferencesDataSource.updateAppSettings { current ->
                if (current.librarySortOption == option) {
                    current.copy(librarySortAscending = !current.librarySortAscending)
                } else {
                    val defaultAsc = option == BookSortOption.TITLE || option == BookSortOption.AUTHOR
                    current.copy(librarySortOption = option, librarySortAscending = defaultAsc)
                }
            }
        }
    }

    fun onSetViewMode(mode: LibraryViewMode) {
        viewModelScope.launch {
            preferencesDataSource.updateAppSettings { it.copy(libraryViewMode = mode) }
        }
    }

    fun importUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            importManager.importUris(uris)
        }
    }

    fun importFolder(treeUri: Uri) {
        viewModelScope.launch {
            val res = importManager.importFromFolder(treeUri)
            if (res.isEmpty()) {
                message.value = "No EPUB files were found in the selected folder."
            }
        }
    }

    fun dismissImportProgress() {
        importManager.dismissProgress()
    }

    fun openBookActions(book: Book) {
        selectedBookForActions.value = book
        viewModelScope.launch {
            val ids = libraryRepository.observeCollectionIdsForBook(book.id).first().toSet()
            bookCollectionIds.value = ids
        }
    }

    fun closeBookActions() {
        selectedBookForActions.value = null
    }

    fun openBookDetails(book: Book) {
        selectedBookForActions.value = null
        selectedBookForDetails.value = book
    }

    fun closeBookDetails() {
        selectedBookForDetails.value = null
    }

    fun toggleFavorite(book: Book) {
        viewModelScope.launch {
            libraryRepository.setFavorite(book.id, !book.isFavorite)
            message.value = if (!book.isFavorite) "Added to Favorites" else "Removed from Favorites"
        }
    }

    fun setReadingStatus(book: Book, status: ReadingStatus) {
        viewModelScope.launch {
            libraryRepository.setReadingStatus(book.id, status)
            message.value = "Marked as ${
                when (status) {
                    ReadingStatus.WANT_TO_READ -> "Want to Read"
                    ReadingStatus.CURRENTLY_READING -> "Currently Reading"
                    ReadingStatus.FINISHED -> "Finished"
                }
            }"
        }
    }

    fun toggleBookInCollection(bookId: String, collectionId: String) {
        viewModelScope.launch {
            val currentlyIn = bookCollectionIds.value.contains(collectionId)
            if (currentlyIn) {
                libraryRepository.removeBookFromCollection(collectionId, bookId)
                bookCollectionIds.update { it - collectionId }
            } else {
                libraryRepository.addBookToCollection(collectionId, bookId)
                bookCollectionIds.update { it + collectionId }
            }
        }
    }

    fun createCollectionAndAdd(name: String, bookId: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val col = libraryRepository.createCollection(name)
            libraryRepository.addBookToCollection(col.id, bookId)
            bookCollectionIds.update { it + col.id }
            message.value = "Added to \"${col.name}\""
        }
    }

    fun updateMetadata(bookId: String, update: BookMetadataUpdate) {
        viewModelScope.launch {
            libraryRepository.updateMetadata(bookId, update)
            message.value = "Book details updated"
            selectedBookForDetails.value = libraryRepository.getBook(bookId)
        }
    }

    fun importCustomCover(bookId: String, uri: Uri, onSaved: (String) -> Unit) {
        viewModelScope.launch {
            val savedPath = importManager.importCustomCover(bookId, uri)
            if (savedPath != null) {
                onSaved(savedPath)
            } else {
                message.value = "Could not load the selected cover image."
            }
        }
    }

    fun removeBook(book: Book, deleteImportedCopy: Boolean) {
        viewModelScope.launch {
            selectedBookForActions.value = null
            selectedBookForDetails.value = null
            libraryRepository.removeFromLibrary(book.id, deleteImportedCopy)
            message.value = if (deleteImportedCopy) {
                "Removed \"${book.title}\" and deleted imported copy"
            } else {
                "Removed \"${book.title}\" from library"
            }
        }
    }

    fun exportAnnotationsMarkdown(book: Book, onReady: (String, String) -> Unit) {
        viewModelScope.launch {
            val highlights = annotationRepository.observeHighlightsForBook(book.id).first()
            val notes = annotationRepository.observeNotesForBook(book.id).first()
            val md = backupManager.formatAnnotationsAsMarkdown(book, highlights, notes)
            onReady(book.title, md)
        }
    }

    fun clearMessage() {
        message.value = null
    }

    private data class Quint(
        val query: String,
        val searchActive: Boolean,
        val shelf: SmartShelf,
        val actionBook: Book?,
        val detailBook: Book?,
    )
}

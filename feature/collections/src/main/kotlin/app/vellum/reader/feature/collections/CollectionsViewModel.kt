package app.vellum.reader.feature.collections

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.vellum.reader.core.database.LibraryRepository
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.BookCollection
import app.vellum.reader.core.model.ReadingStatus
import app.vellum.reader.core.model.SmartShelf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SmartShelfSummary(
    val shelf: SmartShelf,
    val title: String,
    val count: Int,
    val previewCoverPaths: List<String>,
)

data class CollectionsUiState(
    val smartShelves: List<SmartShelfSummary> = emptyList(),
    val collections: List<BookCollection> = emptyList(),
    val allBooks: List<Book> = emptyList(),
    val selectedCollectionId: String? = null,
    val selectedSmartShelf: SmartShelf? = null,
    val booksInSelectedCollection: List<Book> = emptyList(),
    val message: String? = null,
)

@HiltViewModel
class CollectionsViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val selectedCollectionId = MutableStateFlow<String?>(null)
    private val selectedSmartShelf = MutableStateFlow<SmartShelf?>(null)
    private val message = MutableStateFlow<String?>(null)

    private val selectedBooksFlow = selectedCollectionId.combine(libraryRepository.observeAllBooks()) { colId, books ->
        colId to books
    }

    val uiState: StateFlow<CollectionsUiState> = combine(
        libraryRepository.observeAllBooks(),
        libraryRepository.observeCollections(),
        selectedCollectionId,
        selectedSmartShelf,
        message,
    ) { books, collections, activeColId, activeShelf, msg ->
        val smart = listOf(
            SmartShelfSummary(
                SmartShelf.CURRENTLY_READING, "Reading",
                books.count { it.readingStatus == ReadingStatus.CURRENTLY_READING },
                books.filter { it.readingStatus == ReadingStatus.CURRENTLY_READING }.mapNotNull { it.coverPath }.take(3),
            ),
            SmartShelfSummary(
                SmartShelf.WANT_TO_READ, "Want to Read",
                books.count { it.readingStatus == ReadingStatus.WANT_TO_READ },
                books.filter { it.readingStatus == ReadingStatus.WANT_TO_READ }.mapNotNull { it.coverPath }.take(3),
            ),
            SmartShelfSummary(
                SmartShelf.FINISHED, "Finished",
                books.count { it.readingStatus == ReadingStatus.FINISHED },
                books.filter { it.readingStatus == ReadingStatus.FINISHED }.mapNotNull { it.coverPath }.take(3),
            ),
            SmartShelfSummary(
                SmartShelf.FAVORITES, "Favorites",
                books.count { it.isFavorite },
                books.filter { it.isFavorite }.mapNotNull { it.coverPath }.take(3),
            ),
            SmartShelfSummary(
                SmartShelf.RECENTLY_ADDED, "Recent Adds",
                books.size.coerceAtMost(20),
                books.sortedByDescending { it.dateAddedEpochMs }.mapNotNull { it.coverPath }.take(3),
            ),
            SmartShelfSummary(
                SmartShelf.RECENTLY_OPENED, "Last Opened",
                books.count { it.lastOpenedEpochMs != null },
                books.filter { it.lastOpenedEpochMs != null }.sortedByDescending { it.lastOpenedEpochMs }.mapNotNull { it.coverPath }.take(3),
            ),
        )

        val shelfBooks = when (activeShelf) {
            SmartShelf.CURRENTLY_READING -> books.filter { it.readingStatus == ReadingStatus.CURRENTLY_READING }
            SmartShelf.WANT_TO_READ -> books.filter { it.readingStatus == ReadingStatus.WANT_TO_READ }
            SmartShelf.FINISHED -> books.filter { it.readingStatus == ReadingStatus.FINISHED }
            SmartShelf.FAVORITES -> books.filter { it.isFavorite }
            SmartShelf.RECENTLY_ADDED -> books.sortedByDescending { it.dateAddedEpochMs }.take(20)
            SmartShelf.RECENTLY_OPENED -> books.filter { it.lastOpenedEpochMs != null }.sortedByDescending { it.lastOpenedEpochMs }
            else -> emptyList()
        }

        CollectionsUiState(
            smartShelves = smart,
            collections = collections,
            allBooks = books,
            selectedCollectionId = activeColId,
            selectedSmartShelf = activeShelf,
            booksInSelectedCollection = if (activeShelf != null) shelfBooks else emptyList(),
            message = msg,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CollectionsUiState())

    fun observeBooksForCollection(collectionId: String) =
        libraryRepository.observeBooksInCollection(collectionId)

    fun selectCollection(collectionId: String?) {
        selectedSmartShelf.value = null
        selectedCollectionId.value = collectionId
    }

    fun selectSmartShelf(shelf: SmartShelf?) {
        selectedCollectionId.value = null
        selectedSmartShelf.value = shelf
    }

    fun createCollection(name: String, description: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            libraryRepository.createCollection(name, description)
            message.value = "Collection \"${name.trim()}\" created"
        }
    }

    fun renameCollection(id: String, name: String, description: String?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            libraryRepository.renameCollection(id, name, description)
            message.value = "Collection updated"
        }
    }

    fun deleteCollection(id: String) {
        viewModelScope.launch {
            libraryRepository.deleteCollection(id)
            if (selectedCollectionId.value == id) selectedCollectionId.value = null
            message.value = "Collection deleted"
        }
    }

    fun addBookToCollection(collectionId: String, bookId: String) {
        viewModelScope.launch {
            libraryRepository.addBookToCollection(collectionId, bookId)
        }
    }

    fun removeBookFromCollection(collectionId: String, bookId: String) {
        viewModelScope.launch {
            libraryRepository.removeBookFromCollection(collectionId, bookId)
        }
    }

    fun clearMessage() {
        message.value = null
    }
}

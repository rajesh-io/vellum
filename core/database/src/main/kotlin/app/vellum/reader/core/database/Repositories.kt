package app.vellum.reader.core.database

import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.BookCollection
import app.vellum.reader.core.model.BookMetadataUpdate
import app.vellum.reader.core.model.Bookmark
import app.vellum.reader.core.model.CustomFont
import app.vellum.reader.core.model.Highlight
import app.vellum.reader.core.model.HighlightColor
import app.vellum.reader.core.model.Note
import app.vellum.reader.core.model.ReadingSession
import app.vellum.reader.core.model.ReadingStatus
import app.vellum.reader.core.model.VocabularyEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LibraryRepository @Inject constructor(
    private val bookDao: BookDao,
    private val collectionDao: CollectionDao,
) {
    fun observeAllBooks(): Flow<List<Book>> =
        bookDao.observeAllBooks().map { list -> list.map { it.toDomain() } }

    fun observeBook(bookId: String): Flow<Book?> =
        bookDao.observeBookById(bookId).map { it?.toDomain() }

    suspend fun getBook(bookId: String): Book? =
        bookDao.getBookById(bookId)?.toDomain()

    suspend fun getAllBooks(): List<Book> =
        bookDao.getAllBooks().map { it.toDomain() }

    suspend fun findByHash(fileHash: String): Book? =
        bookDao.getBookByHash(fileHash)?.toDomain()

    fun searchBooks(query: String): Flow<List<Book>> =
        if (query.isBlank()) observeAllBooks()
        else bookDao.searchBooks(query.trim()).map { list -> list.map { it.toDomain() } }

    suspend fun addBook(book: Book) {
        bookDao.insertBook(book.toEntity())
    }

    suspend fun upsertBook(book: Book) {
        bookDao.upsertBook(book.toEntity())
    }

    suspend fun updateMetadata(bookId: String, update: BookMetadataUpdate) {
        val current = bookDao.getBookById(bookId) ?: return
        bookDao.updateBook(
            current.copy(
                title = update.title.trim().ifBlank { current.title },
                authors = update.authors.map { it.trim() }.filter { it.isNotBlank() },
                publisher = update.publisher?.trim()?.ifBlank { null },
                description = update.description?.trim()?.ifBlank { null },
                language = update.language?.trim()?.ifBlank { null },
                series = update.series?.trim()?.ifBlank { null },
                seriesIndex = update.seriesIndex,
                genre = update.genre?.trim()?.ifBlank { null },
                tags = update.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
                coverPath = update.coverPath ?: current.coverPath,
            ),
        )
    }

    suspend fun updateProgress(
        bookId: String,
        locatorJson: String?,
        chapterTitle: String?,
        chapterIndex: Int,
        progress: Float,
        position: Int,
        totalPositions: Int,
        timestampMs: Long = System.currentTimeMillis(),
    ) {
        bookDao.updateReadingProgress(
            bookId = bookId,
            locatorJson = locatorJson,
            chapterTitle = chapterTitle,
            chapterIndex = chapterIndex,
            progress = progress.coerceIn(0f, 1f),
            position = position,
            totalPositions = totalPositions,
            timestampMs = timestampMs,
        )
    }

    suspend fun markOpened(bookId: String, timestampMs: Long = System.currentTimeMillis()) {
        bookDao.updateLastOpened(bookId, timestampMs)
    }

    suspend fun addReadingTime(bookId: String, deltaSeconds: Long) {
        if (deltaSeconds > 0L) bookDao.addReadingTime(bookId, deltaSeconds)
    }

    suspend fun setFavorite(bookId: String, favorite: Boolean) {
        bookDao.setFavorite(bookId, favorite)
    }

    suspend fun setReadingStatus(bookId: String, status: ReadingStatus) {
        bookDao.setReadingStatus(bookId, status, System.currentTimeMillis())
    }

    suspend fun removeFromLibrary(bookId: String, deleteImportedFiles: Boolean) {
        val existing = bookDao.getBookById(bookId)
        bookDao.deleteBookById(bookId)
        if (deleteImportedFiles && existing != null) {
            runCatching { File(existing.filePath).delete() }
            existing.coverPath?.let { cover -> runCatching { File(cover).delete() } }
        }
    }

    // Collections
    fun observeCollections(): Flow<List<BookCollection>> = combine(
        collectionDao.observeAllCollections(),
        collectionDao.observeAllLinks(),
        bookDao.observeAllBooks(),
    ) { collections, links, books ->
        val booksById = books.associateBy { it.id }
        val linksByCol = links.groupBy { it.collectionId }
        collections.map { entity ->
            val colLinks = linksByCol[entity.id].orEmpty().sortedByDescending { it.addedAtEpochMs }
            val covers = colLinks.mapNotNull { booksById[it.bookId]?.coverPath }.take(4)
            entity.toDomain(bookCount = colLinks.size, previewCovers = covers)
        }
    }

    fun observeBooksInCollection(collectionId: String): Flow<List<Book>> =
        collectionDao.observeBooksInCollection(collectionId).map { list -> list.map { it.toDomain() } }

    fun observeCollectionIdsForBook(bookId: String): Flow<List<String>> =
        collectionDao.observeCollectionIdsForBook(bookId)

    suspend fun createCollection(name: String, description: String? = null): BookCollection {
        val now = System.currentTimeMillis()
        val entity = CollectionEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            description = description?.trim()?.ifBlank { null },
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
        )
        collectionDao.upsertCollection(entity)
        return entity.toDomain()
    }

    suspend fun upsertCollection(collection: BookCollection) {
        collectionDao.upsertCollection(
            CollectionEntity(
                id = collection.id,
                name = collection.name,
                description = collection.description,
                createdAtEpochMs = collection.createdAtEpochMs,
                updatedAtEpochMs = collection.updatedAtEpochMs,
            ),
        )
    }

    suspend fun renameCollection(id: String, name: String, description: String?) {
        collectionDao.renameCollection(id, name.trim(), description?.trim()?.ifBlank { null }, System.currentTimeMillis())
    }

    suspend fun deleteCollection(id: String) {
        collectionDao.deleteCollection(id)
    }

    suspend fun addBookToCollection(collectionId: String, bookId: String, addedAtMs: Long = System.currentTimeMillis()) {
        collectionDao.addBookToCollection(BookCollectionCrossRef(collectionId, bookId, addedAtMs))
    }

    suspend fun removeBookFromCollection(collectionId: String, bookId: String) {
        collectionDao.removeBookFromCollection(collectionId, bookId)
    }

    suspend fun getAllCollections(): List<BookCollection> =
        collectionDao.getAllCollections().map { it.toDomain() }

    suspend fun getAllCollectionLinks(): List<BookCollectionCrossRef> =
        collectionDao.getAllLinks()
}

@Singleton
class AnnotationRepository @Inject constructor(
    private val dao: AnnotationDao,
) {
    fun observeBookmarksForBook(bookId: String): Flow<List<Bookmark>> =
        dao.observeBookmarksForBook(bookId).map { list -> list.map { it.toDomain() } }

    fun observeHighlightsForBook(bookId: String): Flow<List<Highlight>> =
        dao.observeHighlightsForBook(bookId).map { list -> list.map { it.toDomain() } }

    fun observeAllHighlights(): Flow<List<Highlight>> =
        dao.observeAllHighlights().map { list -> list.map { it.toDomain() } }

    fun observeNotesForBook(bookId: String): Flow<List<Note>> =
        dao.observeNotesForBook(bookId).map { list -> list.map { it.toDomain() } }

    fun observeAllNotes(): Flow<List<Note>> =
        dao.observeAllNotes().map { list -> list.map { it.toDomain() } }

    fun searchNotes(query: String): Flow<List<Note>> =
        if (query.isBlank()) observeAllNotes()
        else dao.searchNotes(query.trim()).map { list -> list.map { it.toDomain() } }

    fun observeVocabulary(): Flow<List<VocabularyEntry>> =
        dao.observeVocabulary().map { list -> list.map { it.toDomain() } }

    suspend fun saveBookmark(bookmark: Bookmark) = dao.upsertBookmark(bookmark.toEntity())
    suspend fun renameBookmark(id: String, title: String) = dao.renameBookmark(id, title.trim())
    suspend fun deleteBookmark(id: String) = dao.deleteBookmark(id)

    suspend fun saveHighlight(highlight: Highlight) = dao.upsertHighlight(highlight.toEntity())
    suspend fun updateHighlightColor(id: String, color: HighlightColor) =
        dao.updateHighlightColor(id, color, System.currentTimeMillis())
    suspend fun updateHighlightNote(id: String, note: String?) =
        dao.updateHighlightNote(id, note?.trim()?.ifBlank { null }, System.currentTimeMillis())
    suspend fun deleteHighlight(id: String) = dao.deleteHighlight(id)

    suspend fun saveNote(note: Note) = dao.upsertNote(note.toEntity())
    suspend fun deleteNote(id: String) = dao.deleteNote(id)

    suspend fun saveVocabulary(entry: VocabularyEntry) = dao.upsertVocabulary(entry.toEntity())
    suspend fun deleteVocabulary(id: String) = dao.deleteVocabulary(id)

    suspend fun getAllBookmarks(): List<Bookmark> = dao.getAllBookmarks().map { it.toDomain() }
    suspend fun getAllHighlights(): List<Highlight> = dao.getAllHighlights().map { it.toDomain() }
    suspend fun getAllNotes(): List<Note> = dao.getAllNotes().map { it.toDomain() }
    suspend fun getAllVocabulary(): List<VocabularyEntry> = dao.getAllVocabulary().map { it.toDomain() }
}

@Singleton
class StatisticsRepository @Inject constructor(
    private val statisticsDao: StatisticsDao,
) {
    fun observeSessions(): Flow<List<ReadingSession>> =
        statisticsDao.observeAllSessions().map { list -> list.map { it.toDomain() } }

    suspend fun getAllSessions(): List<ReadingSession> =
        statisticsDao.getAllSessions().map { it.toDomain() }

    suspend fun recordSession(session: ReadingSession) {
        if (session.durationSeconds >= 5L) {
            statisticsDao.insertSession(session.toEntity())
        }
    }
}

@Singleton
class CustomFontRepository @Inject constructor(
    private val customFontDao: CustomFontDao,
) {
    fun observeCustomFonts(): Flow<List<CustomFont>> =
        customFontDao.observeCustomFonts().map { list -> list.map { it.toDomain() } }

    suspend fun getAllCustomFonts(): List<CustomFont> =
        customFontDao.getAllCustomFonts().map { it.toDomain() }

    suspend fun addCustomFont(font: CustomFont) =
        customFontDao.upsertCustomFont(font.toEntity())

    suspend fun deleteCustomFont(font: CustomFont) {
        customFontDao.deleteCustomFont(font.id)
        runCatching { File(font.filePath).delete() }
    }
}

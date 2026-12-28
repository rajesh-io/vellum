package app.vellum.reader.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import app.vellum.reader.core.model.HighlightColor
import app.vellum.reader.core.model.ReadingStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {
    @Query("SELECT * FROM books ORDER BY COALESCE(last_opened_ms, date_added_ms) DESC")
    fun observeAllBooks(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books ORDER BY COALESCE(last_opened_ms, date_added_ms) DESC")
    suspend fun getAllBooks(): List<BookEntity>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    fun observeBookById(id: String): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :id LIMIT 1")
    suspend fun getBookById(id: String): BookEntity?

    @Query("SELECT * FROM books WHERE file_hash = :hash LIMIT 1")
    suspend fun getBookByHash(hash: String): BookEntity?

    @Query(
        """
        SELECT * FROM books
        WHERE title LIKE '%' || :query || '%'
           OR authors LIKE '%' || :query || '%'
           OR file_name LIKE '%' || :query || '%'
           OR COALESCE(series, '') LIKE '%' || :query || '%'
           OR COALESCE(publisher, '') LIKE '%' || :query || '%'
           OR tags LIKE '%' || :query || '%'
        ORDER BY COALESCE(last_opened_ms, date_added_ms) DESC
        """
    )
    fun searchBooks(query: String): Flow<List<BookEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBook(book: BookEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: BookEntity)

    @Update
    suspend fun updateBook(book: BookEntity)

    @Query(
        """
        UPDATE books SET
            current_locator_json = :locatorJson,
            current_chapter_title = :chapterTitle,
            current_chapter_index = :chapterIndex,
            progress = :progress,
            current_position = :position,
            total_positions = CASE WHEN :totalPositions > 0 THEN :totalPositions ELSE total_positions END,
            last_opened_ms = :timestampMs,
            reading_status = CASE
                WHEN :progress >= 0.99 THEN 'FINISHED'
                WHEN :progress > 0.0 AND reading_status = 'WANT_TO_READ' THEN 'CURRENTLY_READING'
                ELSE reading_status
            END,
            date_finished_ms = CASE
                WHEN :progress >= 0.99 AND date_finished_ms IS NULL THEN :timestampMs
                ELSE date_finished_ms
            END
        WHERE id = :bookId
        """
    )
    suspend fun updateReadingProgress(
        bookId: String,
        locatorJson: String?,
        chapterTitle: String?,
        chapterIndex: Int,
        progress: Float,
        position: Int,
        totalPositions: Int,
        timestampMs: Long,
    )

    @Query("UPDATE books SET total_reading_time_sec = total_reading_time_sec + :deltaSec WHERE id = :bookId")
    suspend fun addReadingTime(bookId: String, deltaSec: Long)

    @Query("UPDATE books SET is_favorite = :favorite WHERE id = :bookId")
    suspend fun setFavorite(bookId: String, favorite: Boolean)

    @Query(
        """
        UPDATE books SET
            reading_status = :status,
            date_finished_ms = CASE WHEN :status = 'FINISHED' THEN COALESCE(date_finished_ms, :nowMs) ELSE date_finished_ms END
        WHERE id = :bookId
        """
    )
    suspend fun setReadingStatus(bookId: String, status: ReadingStatus, nowMs: Long)

    @Query("UPDATE books SET last_opened_ms = :timestampMs WHERE id = :bookId")
    suspend fun updateLastOpened(bookId: String, timestampMs: Long)

    @Query("DELETE FROM books WHERE id = :bookId")
    suspend fun deleteBookById(bookId: String)
}

@Dao
interface CollectionDao {
    @Query("SELECT * FROM collections ORDER BY name COLLATE NOCASE ASC")
    fun observeAllCollections(): Flow<List<CollectionEntity>>

    @Query("SELECT * FROM collections ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllCollections(): List<CollectionEntity>

    @Query("SELECT * FROM book_collection_cross_ref")
    fun observeAllLinks(): Flow<List<BookCollectionCrossRef>>

    @Query("SELECT * FROM book_collection_cross_ref")
    suspend fun getAllLinks(): List<BookCollectionCrossRef>

    @Query(
        """
        SELECT b.* FROM books b
        INNER JOIN book_collection_cross_ref ref ON b.id = ref.book_id
        WHERE ref.collection_id = :collectionId
        ORDER BY ref.added_at_ms DESC
        """
    )
    fun observeBooksInCollection(collectionId: String): Flow<List<BookEntity>>

    @Query("SELECT collection_id FROM book_collection_cross_ref WHERE book_id = :bookId")
    fun observeCollectionIdsForBook(bookId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCollection(collection: CollectionEntity)

    @Query("UPDATE collections SET name = :name, description = :description, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun renameCollection(id: String, name: String, description: String?, updatedAtMs: Long)

    @Query("DELETE FROM collections WHERE id = :id")
    suspend fun deleteCollection(id: String)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addBookToCollection(ref: BookCollectionCrossRef)

    @Query("DELETE FROM book_collection_cross_ref WHERE collection_id = :collectionId AND book_id = :bookId")
    suspend fun removeBookFromCollection(collectionId: String, bookId: String)
}

@Dao
interface AnnotationDao {
    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE book_id = :bookId ORDER BY chapter_index ASC, progress ASC")
    fun observeBookmarksForBook(bookId: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY created_at_ms DESC")
    suspend fun getAllBookmarks(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(bookmark: BookmarkEntity)

    @Query("UPDATE bookmarks SET title = :title WHERE id = :id")
    suspend fun renameBookmark(id: String, title: String)

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: String)

    // Highlights
    @Query("SELECT * FROM highlights WHERE book_id = :bookId ORDER BY chapter_index ASC, progress ASC")
    fun observeHighlightsForBook(bookId: String): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights ORDER BY created_at_ms DESC")
    fun observeAllHighlights(): Flow<List<HighlightEntity>>

    @Query("SELECT * FROM highlights ORDER BY created_at_ms DESC")
    suspend fun getAllHighlights(): List<HighlightEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHighlight(highlight: HighlightEntity)

    @Query("UPDATE highlights SET color = :color, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateHighlightColor(id: String, color: HighlightColor, updatedAtMs: Long)

    @Query("UPDATE highlights SET note = :note, updated_at_ms = :updatedAtMs WHERE id = :id")
    suspend fun updateHighlightNote(id: String, note: String?, updatedAtMs: Long)

    @Query("DELETE FROM highlights WHERE id = :id")
    suspend fun deleteHighlight(id: String)

    // Notes
    @Query("SELECT * FROM notes WHERE book_id = :bookId ORDER BY chapter_index ASC, updated_at_ms DESC")
    fun observeNotesForBook(bookId: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updated_at_ms DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes ORDER BY updated_at_ms DESC")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query(
        """
        SELECT * FROM notes
        WHERE content LIKE '%' || :query || '%'
           OR COALESCE(title, '') LIKE '%' || :query || '%'
           OR COALESCE(quote_text, '') LIKE '%' || :query || '%'
        ORDER BY updated_at_ms DESC
        """
    )
    fun searchNotes(query: String): Flow<List<NoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: String)

    // Vocabulary
    @Query("SELECT * FROM vocabulary ORDER BY created_at_ms DESC")
    fun observeVocabulary(): Flow<List<VocabularyEntity>>

    @Query("SELECT * FROM vocabulary ORDER BY created_at_ms DESC")
    suspend fun getAllVocabulary(): List<VocabularyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVocabulary(entry: VocabularyEntity)

    @Query("DELETE FROM vocabulary WHERE id = :id")
    suspend fun deleteVocabulary(id: String)
}

@Dao
interface StatisticsDao {
    @Query("SELECT * FROM reading_sessions ORDER BY started_at_ms DESC")
    fun observeAllSessions(): Flow<List<ReadingSessionEntity>>

    @Query("SELECT * FROM reading_sessions ORDER BY started_at_ms DESC")
    suspend fun getAllSessions(): List<ReadingSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: ReadingSessionEntity)

    @Query("DELETE FROM reading_sessions WHERE book_id = :bookId")
    suspend fun deleteSessionsForBook(bookId: String)
}

@Dao
interface CustomFontDao {
    @Query("SELECT * FROM custom_fonts ORDER BY name COLLATE NOCASE ASC")
    fun observeCustomFonts(): Flow<List<CustomFontEntity>>

    @Query("SELECT * FROM custom_fonts ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllCustomFonts(): List<CustomFontEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomFont(font: CustomFontEntity)

    @Query("DELETE FROM custom_fonts WHERE id = :id")
    suspend fun deleteCustomFont(id: String)
}

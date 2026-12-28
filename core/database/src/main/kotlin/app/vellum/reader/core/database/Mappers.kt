package app.vellum.reader.core.database

import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.BookCollection
import app.vellum.reader.core.model.Bookmark
import app.vellum.reader.core.model.CustomFont
import app.vellum.reader.core.model.Highlight
import app.vellum.reader.core.model.Note
import app.vellum.reader.core.model.ReadingSession
import app.vellum.reader.core.model.VocabularyEntry

fun BookEntity.toDomain(): Book = Book(
    id = id,
    title = title,
    authors = authors,
    publisher = publisher,
    description = description,
    language = language,
    identifier = identifier,
    publicationDate = publicationDate,
    series = series,
    seriesIndex = seriesIndex,
    genre = genre,
    tags = tags,
    epubVersion = epubVersion,
    isFixedLayout = isFixedLayout,
    filePath = filePath,
    fileName = fileName,
    fileSizeBytes = fileSizeBytes,
    fileHash = fileHash,
    coverPath = coverPath,
    readingStatus = readingStatus,
    isFavorite = isFavorite,
    currentLocatorJson = currentLocatorJson,
    currentChapterTitle = currentChapterTitle,
    currentChapterIndex = currentChapterIndex,
    progress = progress,
    totalPositions = totalPositions,
    currentPosition = currentPosition,
    totalReadingTimeSeconds = totalReadingTimeSeconds,
    estimatedWordCount = estimatedWordCount,
    dateAddedEpochMs = dateAddedEpochMs,
    lastOpenedEpochMs = lastOpenedEpochMs,
    dateFinishedEpochMs = dateFinishedEpochMs,
)

fun Book.toEntity(): BookEntity = BookEntity(
    id = id,
    title = title,
    authors = authors,
    publisher = publisher,
    description = description,
    language = language,
    identifier = identifier,
    publicationDate = publicationDate,
    series = series,
    seriesIndex = seriesIndex,
    genre = genre,
    tags = tags,
    epubVersion = epubVersion,
    isFixedLayout = isFixedLayout,
    filePath = filePath,
    fileName = fileName,
    fileSizeBytes = fileSizeBytes,
    fileHash = fileHash,
    coverPath = coverPath,
    readingStatus = readingStatus,
    isFavorite = isFavorite,
    currentLocatorJson = currentLocatorJson,
    currentChapterTitle = currentChapterTitle,
    currentChapterIndex = currentChapterIndex,
    progress = progress,
    totalPositions = totalPositions,
    currentPosition = currentPosition,
    totalReadingTimeSeconds = totalReadingTimeSeconds,
    estimatedWordCount = estimatedWordCount,
    dateAddedEpochMs = dateAddedEpochMs,
    lastOpenedEpochMs = lastOpenedEpochMs,
    dateFinishedEpochMs = dateFinishedEpochMs,
)

fun CollectionEntity.toDomain(bookCount: Int = 0, previewCovers: List<String> = emptyList()): BookCollection =
    BookCollection(
        id = id,
        name = name,
        description = description,
        createdAtEpochMs = createdAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
        bookCount = bookCount,
        previewCoverPaths = previewCovers,
    )

fun BookmarkEntity.toDomain(): Bookmark = Bookmark(
    id = id,
    bookId = bookId,
    title = title,
    locatorJson = locatorJson,
    chapterTitle = chapterTitle,
    chapterIndex = chapterIndex,
    progress = progress,
    excerpt = excerpt,
    createdAtEpochMs = createdAtEpochMs,
)

fun Bookmark.toEntity(): BookmarkEntity = BookmarkEntity(
    id = id,
    bookId = bookId,
    title = title,
    locatorJson = locatorJson,
    chapterTitle = chapterTitle,
    chapterIndex = chapterIndex,
    progress = progress,
    excerpt = excerpt,
    createdAtEpochMs = createdAtEpochMs,
)

fun HighlightEntity.toDomain(): Highlight = Highlight(
    id = id,
    bookId = bookId,
    text = text,
    color = color,
    locatorJson = locatorJson,
    chapterTitle = chapterTitle,
    chapterIndex = chapterIndex,
    progress = progress,
    note = note,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun Highlight.toEntity(): HighlightEntity = HighlightEntity(
    id = id,
    bookId = bookId,
    text = text,
    color = color,
    locatorJson = locatorJson,
    chapterTitle = chapterTitle,
    chapterIndex = chapterIndex,
    progress = progress,
    note = note,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun NoteEntity.toDomain(): Note = Note(
    id = id,
    bookId = bookId,
    highlightId = highlightId,
    title = title,
    content = content,
    quoteText = quoteText,
    locatorJson = locatorJson,
    chapterTitle = chapterTitle,
    chapterIndex = chapterIndex,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    bookId = bookId,
    highlightId = highlightId,
    title = title,
    content = content,
    quoteText = quoteText,
    locatorJson = locatorJson,
    chapterTitle = chapterTitle,
    chapterIndex = chapterIndex,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun VocabularyEntity.toDomain(): VocabularyEntry = VocabularyEntry(
    id = id,
    word = word,
    definition = definition,
    pronunciation = pronunciation,
    contextSentence = contextSentence,
    bookId = bookId,
    bookTitle = bookTitle,
    createdAtEpochMs = createdAtEpochMs,
)

fun VocabularyEntry.toEntity(): VocabularyEntity = VocabularyEntity(
    id = id,
    word = word,
    definition = definition,
    pronunciation = pronunciation,
    contextSentence = contextSentence,
    bookId = bookId,
    bookTitle = bookTitle,
    createdAtEpochMs = createdAtEpochMs,
)

fun ReadingSessionEntity.toDomain(): ReadingSession = ReadingSession(
    id = id,
    bookId = bookId,
    startedAtEpochMs = startedAtEpochMs,
    endedAtEpochMs = endedAtEpochMs,
    durationSeconds = durationSeconds,
    startProgress = startProgress,
    endProgress = endProgress,
    dayEpochDay = dayEpochDay,
)

fun ReadingSession.toEntity(): ReadingSessionEntity = ReadingSessionEntity(
    id = id,
    bookId = bookId,
    startedAtEpochMs = startedAtEpochMs,
    endedAtEpochMs = endedAtEpochMs,
    durationSeconds = durationSeconds,
    startProgress = startProgress,
    endProgress = endProgress,
    dayEpochDay = dayEpochDay,
)

fun CustomFontEntity.toDomain(): CustomFont = CustomFont(
    id = id,
    name = name,
    filePath = filePath,
    addedAtEpochMs = addedAtEpochMs,
)

fun CustomFont.toEntity(): CustomFontEntity = CustomFontEntity(
    id = id,
    name = name,
    filePath = filePath,
    addedAtEpochMs = addedAtEpochMs,
)

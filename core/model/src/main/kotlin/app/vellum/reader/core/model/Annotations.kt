package app.vellum.reader.core.model

import kotlinx.serialization.Serializable

@Serializable
data class BookCollection(
    val id: String,
    val name: String,
    val description: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val bookCount: Int = 0,
    val previewCoverPaths: List<String> = emptyList(),
)

@Serializable
enum class HighlightColor(val hex: Long, val darkHex: Long, val label: String) {
    AMBER(0xFFF6D888, 0xFF8C6E23, "Amber"),
    SAGE(0xFFC3DFB6, 0xFF3E6337, "Sage"),
    ROSE(0xFFF1C0BE, 0xFF7D3E3C, "Rose"),
    SKY(0xFFBCD9EB, 0xFF355C73, "Sky"),
    LAVENDER(0xFFD7C8E8, 0xFF5A4573, "Lavender"),
}

@Serializable
data class Bookmark(
    val id: String,
    val bookId: String,
    val title: String,
    val locatorJson: String,
    val chapterTitle: String? = null,
    val chapterIndex: Int = 0,
    val progress: Float = 0f,
    val excerpt: String? = null,
    val createdAtEpochMs: Long,
)

@Serializable
data class Highlight(
    val id: String,
    val bookId: String,
    val text: String,
    val color: HighlightColor = HighlightColor.AMBER,
    val locatorJson: String,
    val chapterTitle: String? = null,
    val chapterIndex: Int = 0,
    val progress: Float = 0f,
    val note: String? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class Note(
    val id: String,
    val bookId: String,
    val highlightId: String? = null,
    val title: String? = null,
    val content: String,
    val quoteText: String? = null,
    val locatorJson: String? = null,
    val chapterTitle: String? = null,
    val chapterIndex: Int = 0,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class VocabularyEntry(
    val id: String,
    val word: String,
    val definition: String,
    val pronunciation: String? = null,
    val contextSentence: String? = null,
    val bookId: String? = null,
    val bookTitle: String? = null,
    val createdAtEpochMs: Long,
)

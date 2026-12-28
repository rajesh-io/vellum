package app.vellum.reader.feature.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.designsystem.VellumBookCover
import app.vellum.reader.core.designsystem.VellumDivider
import app.vellum.reader.core.designsystem.VellumFilterChip
import app.vellum.reader.core.designsystem.VellumIconButton
import app.vellum.reader.core.designsystem.VellumPrimaryButton
import app.vellum.reader.core.designsystem.VellumProgressBar
import app.vellum.reader.core.designsystem.VellumSecondaryButton
import app.vellum.reader.core.designsystem.VellumSettingsRow
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.BookCollection
import app.vellum.reader.core.model.BookMetadataUpdate
import app.vellum.reader.core.model.ImportProgressState
import app.vellum.reader.core.model.ImportStatus
import app.vellum.reader.core.model.ReadingStatus
import app.vellum.reader.core.ui.ReadingStatusBadge

@Composable
fun ImportProgressBanner(
    progress: ImportProgressState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    val importedCount = progress.results.count { it.status == ImportStatus.IMPORTED }
    val dupCount = progress.results.count { it.status == ImportStatus.DUPLICATE }
    val failedCount = progress.results.count { it.status == ImportStatus.FAILED }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceElevated,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (progress.isImporting) {
                        "Importing ${progress.completedCount}/${progress.totalCount}…"
                    } else {
                        "Import complete"
                    },
                    style = VellumTheme.typography.bodyCompact.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (!progress.isImporting) {
                    VellumIconButton(
                        icon = Icons.Outlined.Close,
                        contentDescription = "Dismiss import summary",
                        onClick = onDismiss,
                        size = 18.dp,
                    )
                }
            }
            if (progress.isImporting) {
                Spacer(Modifier.height(6.dp))
                val fraction = if (progress.totalCount > 0) {
                    progress.completedCount.toFloat() / progress.totalCount.toFloat()
                } else 0f
                VellumProgressBar(progress = fraction)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = listOfNotNull(progress.currentStage, progress.currentFileName).joinToString(" · "),
                    style = VellumTheme.typography.caption,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = buildString {
                        append("$importedCount imported")
                        if (dupCount > 0) append(" · $dupCount duplicate")
                        if (failedCount > 0) append(" · $failedCount failed")
                    },
                    style = VellumTheme.typography.caption,
                    color = if (failedCount > 0) colors.warning else colors.success,
                )
                progress.results.filter { it.status != ImportStatus.IMPORTED }.take(3).forEach { res ->
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (res.status == ImportStatus.DUPLICATE) Icons.Outlined.WarningAmber else Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = if (res.status == ImportStatus.DUPLICATE) colors.warning else colors.error,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "${res.fileName}: ${res.message.orEmpty()}",
                            style = VellumTheme.typography.caption.copy(fontSize = 11.sp),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookActionsSheet(
    book: Book,
    collections: List<BookCollection>,
    assignedCollectionIds: Set<String>,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSetStatus: (ReadingStatus) -> Unit,
    onToggleCollection: (String) -> Unit,
    onCreateCollection: (String) -> Unit,
    onViewDetails: () -> Unit,
    onExportAnnotations: () -> Unit,
    onRemove: (Boolean) -> Unit,
) {
    val colors = VellumTheme.colors
    var showCollectionsDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleteFileAlso by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
    ) {
        Column(modifier = Modifier.padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VellumBookCover(
                    title = book.title,
                    author = book.displayAuthor,
                    coverPath = book.coverPath,
                    modifier = Modifier.width(50.dp),
                    cornerRadius = 4.dp,
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = book.title,
                        style = VellumTheme.typography.bookTitle.copy(fontSize = 16.sp),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = book.displayAuthor,
                        style = VellumTheme.typography.authorName,
                        color = colors.textSecondary,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(4.dp))
                    ReadingStatusBadge(status = book.readingStatus)
                }
            }
            Spacer(Modifier.height(10.dp))
            VellumDivider()

            // Status quick switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReadingStatus.entries.forEach { st ->
                    val label = when (st) {
                        ReadingStatus.WANT_TO_READ -> "Want to Read"
                        ReadingStatus.CURRENTLY_READING -> "Reading"
                        ReadingStatus.FINISHED -> "Finished"
                    }
                    VellumFilterChip(
                        label = label,
                        selected = book.readingStatus == st,
                        onClick = { onSetStatus(st) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            VellumDivider()

            VellumSettingsRow(
                title = if (book.isStarted) "Resume Reading (${book.progressPercent}%)" else "Start Reading",
                leadingIcon = Icons.AutoMirrored.Outlined.MenuBook,
                onClick = onOpen,
            )
            VellumSettingsRow(
                title = if (book.isFavorite) "Remove from Favorites" else "Add to Favorites",
                leadingIcon = if (book.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                onClick = onToggleFavorite,
            )
            VellumSettingsRow(
                title = "Add to Collection",
                leadingIcon = Icons.Outlined.FolderOpen,
                trailingText = if (assignedCollectionIds.isNotEmpty()) "${assignedCollectionIds.size} selected" else null,
                onClick = { showCollectionsDialog = true },
            )
            VellumSettingsRow(
                title = "Book Details & Edit Metadata",
                leadingIcon = Icons.Outlined.Edit,
                onClick = onViewDetails,
            )
            VellumSettingsRow(
                title = "Export Annotations (Markdown)",
                leadingIcon = Icons.Outlined.Share,
                onClick = onExportAnnotations,
            )
            VellumDivider()
            VellumSettingsRow(
                title = "Remove from Library",
                leadingIcon = Icons.Outlined.DeleteOutline,
                onClick = { showDeleteConfirm = true },
            )
        }
    }

    if (showCollectionsDialog) {
        var newColName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCollectionsDialog = false },
            containerColor = colors.surface,
            title = { Text("Add to Collection", style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    collections.forEach { col ->
                        val checked = assignedCollectionIds.contains(col.id)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleCollection(col.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = checked, onCheckedChange = { onToggleCollection(col.id) })
                            Spacer(Modifier.width(8.dp))
                            Text(col.name, color = colors.textPrimary, style = VellumTheme.typography.body)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newColName,
                        onValueChange = { newColName = it },
                        label = { Text("New collection") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (newColName.isNotBlank()) {
                        VellumSecondaryButton(
                            text = "Create \"${newColName.trim()}\"",
                            onClick = {
                                onCreateCollection(newColName.trim())
                                newColName = ""
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCollectionsDialog = false }) { Text("Done", color = colors.accent) }
            },
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = colors.surface,
            title = { Text("Remove \"${book.title}\"?", style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
            text = {
                Column {
                    Text(
                        "This removes the book and its reading progress, bookmarks, and notes from Vellum. Your original EPUB outside the app is never modified.",
                        style = VellumTheme.typography.bodyCompact,
                        color = colors.textSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { deleteFileAlso = !deleteFileAlso },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = deleteFileAlso, onCheckedChange = { deleteFileAlso = it })
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Also delete Vellum's imported copy (${FormatUtils.formatFileSize(book.fileSizeBytes)})",
                            style = VellumTheme.typography.caption,
                            color = colors.textPrimary,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onRemove(deleteFileAlso)
                    },
                ) {
                    Text("Remove", color = colors.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = colors.textSecondary)
                }
            },
        )
    }
}

@Composable
fun BookDetailsDialog(
    book: Book,
    onDismiss: () -> Unit,
    onOpen: () -> Unit,
    onSaveMetadata: (BookMetadataUpdate) -> Unit,
    onPickCover: (Uri, (String) -> Unit) -> Unit,
) {
    val colors = VellumTheme.colors
    var editing by remember { mutableStateOf(false) }
    var title by remember(book) { mutableStateOf(book.title) }
    var authors by remember(book) { mutableStateOf(book.authors.joinToString(", ")) }
    var publisher by remember(book) { mutableStateOf(book.publisher.orEmpty()) }
    var description by remember(book) { mutableStateOf(book.description.orEmpty()) }
    var language by remember(book) { mutableStateOf(book.language.orEmpty()) }
    var series by remember(book) { mutableStateOf(book.series.orEmpty()) }
    var seriesIndex by remember(book) { mutableStateOf(book.seriesIndex?.toString().orEmpty()) }
    var genre by remember(book) { mutableStateOf(book.genre.orEmpty()) }
    var tags by remember(book) { mutableStateOf(book.tags.joinToString(", ")) }
    var customCoverPath by remember(book) { mutableStateOf(book.coverPath) }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) onPickCover(uri) { path -> customCoverPath = path }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (editing) "Edit Metadata" else "Book Details",
                    style = VellumTheme.typography.bookTitle,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                VellumIconButton(
                    icon = if (editing) Icons.Outlined.Info else Icons.Outlined.Edit,
                    contentDescription = if (editing) "View details" else "Edit metadata",
                    onClick = { editing = !editing },
                    size = 20.dp,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    VellumBookCover(
                        title = title,
                        author = authors.ifBlank { book.displayAuthor },
                        coverPath = customCoverPath,
                        modifier = Modifier.width(72.dp),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(book.title, style = VellumTheme.typography.bookTitleCompact.copy(fontSize = 15.sp), color = colors.textPrimary)
                        Text(book.displayAuthor, style = VellumTheme.typography.caption, color = colors.textSecondary)
                        if (editing) {
                            TextButton(onClick = { coverPicker.launch(arrayOf("image/*")) }) {
                                Text("Choose custom cover", color = colors.accent, fontSize = 12.sp)
                            }
                        } else {
                            ReadingStatusBadge(status = book.readingStatus)
                        }
                    }
                }

                if (editing) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = authors, onValueChange = { authors = it }, label = { Text("Author(s), comma-separated") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = publisher, onValueChange = { publisher = it }, label = { Text("Publisher") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, maxLines = 4, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = language, onValueChange = { language = it }, label = { Text("Language") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = genre, onValueChange = { genre = it }, label = { Text("Genre") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = series, onValueChange = { series = it }, label = { Text("Series") }, singleLine = true, modifier = Modifier.weight(1.6f))
                        OutlinedTextField(value = seriesIndex, onValueChange = { seriesIndex = it }, label = { Text("#") }, singleLine = true, modifier = Modifier.weight(0.7f))
                    }
                    OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags, comma-separated") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                } else {
                    if (!book.description.isNullOrBlank()) {
                        Text(book.description!!, style = VellumTheme.typography.bodyCompact, color = colors.textPrimary)
                        VellumDivider()
                    }
                    DetailRow("Publisher", book.publisher ?: "—")
                    DetailRow("Language", book.language?.uppercase() ?: "—")
                    DetailRow("Series", book.series?.let { s -> book.seriesIndex?.let { "$s #$it" } ?: s } ?: "—")
                    DetailRow("Genre", book.genre ?: "—")
                    DetailRow("Published", book.publicationDate ?: "—")
                    DetailRow("EPUB Format", "EPUB ${book.epubVersion ?: "?"} · ${if (book.isFixedLayout) "Fixed Layout" else "Reflowable"}")
                    DetailRow("File Size", FormatUtils.formatFileSize(book.fileSizeBytes))
                    DetailRow("Progress", "${book.progressPercent}% · ${FormatUtils.formatReadingTime(book.totalReadingTimeSeconds)} read")
                    FormatUtils.estimateMinutesRemaining(book.progress, book.totalReadingTimeSeconds, book.estimatedWordCount)?.let { rem ->
                        DetailRow("Est. Remaining", FormatUtils.formatMinutes(rem))
                    }
                    if (book.tags.isNotEmpty()) {
                        DetailRow("Tags", book.tags.joinToString(", "))
                    }
                }
            }
        },
        confirmButton = {
            if (editing) {
                VellumPrimaryButton(
                    text = "Save",
                    onClick = {
                        onSaveMetadata(
                            BookMetadataUpdate(
                                title = title,
                                authors = authors.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                publisher = publisher,
                                description = description,
                                language = language,
                                series = series,
                                seriesIndex = seriesIndex.toDoubleOrNull(),
                                genre = genre,
                                tags = tags.split(",").map { it.trim() }.filter { it.isNotBlank() },
                                coverPath = customCoverPath,
                            ),
                        )
                        editing = false
                    },
                )
            } else {
                VellumPrimaryButton(text = if (book.isStarted) "Resume" else "Read", onClick = onOpen)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = colors.textSecondary) }
        },
    )
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = VellumTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = VellumTheme.typography.caption, color = colors.textSecondary)
        Spacer(Modifier.width(12.dp))
        Text(value, style = VellumTheme.typography.caption.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary, maxLines = 2)
    }
}

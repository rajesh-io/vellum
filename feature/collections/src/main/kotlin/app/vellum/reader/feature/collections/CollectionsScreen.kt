package app.vellum.reader.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vellum.reader.core.designsystem.VellumBookCover
import app.vellum.reader.core.designsystem.VellumDivider
import app.vellum.reader.core.designsystem.VellumEmptyState
import app.vellum.reader.core.designsystem.VellumIconButton
import app.vellum.reader.core.designsystem.VellumPrimaryButton
import app.vellum.reader.core.designsystem.VellumSectionHeader
import app.vellum.reader.core.designsystem.VellumSpacing
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.BookCollection
import app.vellum.reader.core.model.SmartShelf
import app.vellum.reader.core.ui.BookListItem

@Composable
fun CollectionsRoute(
    onOpenBook: (String) -> Unit,
    viewModel: CollectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showCreateDialog by remember { mutableStateOf(false) }

    val selectedCollection = state.collections.find { it.id == state.selectedCollectionId }
    val collectionBooks by if (selectedCollection != null) {
        viewModel.observeBooksForCollection(selectedCollection.id).collectAsStateWithLifecycle(emptyList())
    } else {
        remember { mutableStateOf(emptyList()) }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (selectedCollection != null) {
            CollectionDetailContent(
                collection = selectedCollection,
                books = collectionBooks,
                allBooks = state.allBooks,
                onBack = { viewModel.selectCollection(null) },
                onOpenBook = onOpenBook,
                onRename = { name, desc -> viewModel.renameCollection(selectedCollection.id, name, desc) },
                onDelete = { viewModel.deleteCollection(selectedCollection.id) },
                onAddBook = { bookId -> viewModel.addBookToCollection(selectedCollection.id, bookId) },
                onRemoveBook = { bookId -> viewModel.removeBookFromCollection(selectedCollection.id, bookId) },
            )
        } else if (state.selectedSmartShelf != null) {
            val shelfSummary = state.smartShelves.find { it.shelf == state.selectedSmartShelf }
            SmartShelfDetailContent(
                title = shelfSummary?.title ?: "Shelf",
                books = state.booksInSelectedCollection,
                onBack = { viewModel.selectSmartShelf(null) },
                onOpenBook = onOpenBook,
            )
        } else {
            CollectionsScreenContent(
                state = state,
                onCreateClick = { showCreateDialog = true },
                onOpenSmartShelf = { viewModel.selectSmartShelf(it) },
                onOpenCollection = { viewModel.selectCollection(it.id) },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
        )
    }

    if (showCreateDialog) {
        CollectionEditorDialog(
            title = "New Collection",
            initialName = "",
            initialDescription = "",
            onDismiss = { showCreateDialog = false },
            onSave = { name, desc ->
                viewModel.createCollection(name, desc)
                showCreateDialog = false
            },
        )
    }
}

@Composable
fun CollectionsScreenContent(
    state: CollectionsUiState,
    onCreateClick: () -> Unit,
    onOpenSmartShelf: (SmartShelf) -> Unit,
    onOpenCollection: (BookCollection) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = VellumSpacing.screenHorizontal, end = 8.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Collections",
                style = VellumTheme.typography.displayHeading.copy(fontSize = 27.sp),
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            VellumIconButton(
                icon = Icons.Outlined.Add,
                contentDescription = "Create collection",
                onClick = onCreateClick,
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = VellumSpacing.screenHorizontal, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "smart_header") {
                VellumSectionHeader(title = "Shelves")
            }
            items(state.smartShelves.chunked(2), key = { "smart_row_${it.first().shelf}" }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { summary ->
                        SmartShelfTile(
                            summary = summary,
                            onClick = { onOpenSmartShelf(summary.shelf) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            item(key = "user_cols_header") {
                Spacer(Modifier.height(10.dp))
                VellumSectionHeader(
                    title = "Your Collections",
                    actionLabel = "New",
                    onActionClick = onCreateClick,
                )
            }

            if (state.collections.isEmpty()) {
                item(key = "empty_cols") {
                    VellumEmptyState(
                        icon = Icons.Outlined.FolderOpen,
                        title = "No custom collections yet",
                        message = "Group books by theme, research topic, reading mood, or book club.",
                        actionLabel = "Create Collection",
                        onAction = onCreateClick,
                    )
                }
            } else {
                items(state.collections, key = { it.id }) { col ->
                    CollectionRowTile(
                        collection = col,
                        onClick = { onOpenCollection(col) },
                    )
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun SmartShelfTile(
    summary: SmartShelfSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    val icon: ImageVector = when (summary.shelf) {
        SmartShelf.CURRENTLY_READING -> Icons.AutoMirrored.Outlined.MenuBook
        SmartShelf.WANT_TO_READ -> Icons.Outlined.BookmarkBorder
        SmartShelf.FINISHED -> Icons.Outlined.CheckCircleOutline
        SmartShelf.FAVORITES -> Icons.Outlined.FavoriteBorder
        SmartShelf.RECENTLY_ADDED -> Icons.Outlined.Schedule
        SmartShelf.RECENTLY_OPENED -> Icons.Outlined.History
        SmartShelf.ALL -> Icons.Outlined.FolderOpen
    }
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.accentContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = colors.accent, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.title,
                    style = VellumTheme.typography.bodyCompact.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${summary.count} ${if (summary.count == 1) "book" else "books"}",
                    style = VellumTheme.typography.caption,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun CollectionRowTile(
    collection: BookCollection,
    onClick: () -> Unit,
) {
    val colors = VellumTheme.colors
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Overlapping cover stack preview
            Box(modifier = Modifier.width(66.dp).height(64.dp), contentAlignment = Alignment.CenterStart) {
                if (collection.previewCoverPaths.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(64.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(colors.surfaceElevated),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Outlined.FolderOpen, null, tint = colors.textTertiary, modifier = Modifier.size(20.dp))
                    }
                } else {
                    collection.previewCoverPaths.take(3).reversed().forEachIndexed { idx, path ->
                        VellumBookCover(
                            title = collection.name,
                            author = "",
                            coverPath = path,
                            modifier = Modifier
                                .padding(start = (idx * 10).dp)
                                .width(40.dp),
                            cornerRadius = 3.dp,
                            elevation = 2.dp,
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = collection.name,
                    style = VellumTheme.typography.bookTitle.copy(fontSize = 16.sp),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!collection.description.isNullOrBlank()) {
                    Text(
                        text = collection.description!!,
                        style = VellumTheme.typography.caption,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${collection.bookCount} ${if (collection.bookCount == 1) "volume" else "volumes"}",
                    style = VellumTheme.typography.metadata,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun CollectionDetailContent(
    collection: BookCollection,
    books: List<Book>,
    allBooks: List<Book>,
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
    onRename: (String, String?) -> Unit,
    onDelete: () -> Unit,
    onAddBook: (String) -> Unit,
    onRemoveBook: (String) -> Unit,
) {
    val colors = VellumTheme.colors
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VellumIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
            Column(modifier = Modifier.weight(1f)) {
                Text(collection.name, style = VellumTheme.typography.screenHeading.copy(fontSize = 21.sp), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${books.size} ${if (books.size == 1) "volume" else "volumes"}", style = VellumTheme.typography.caption, color = colors.textSecondary)
            }
            VellumIconButton(Icons.Outlined.Add, "Add books", { showPicker = true })
            VellumIconButton(Icons.Outlined.Edit, "Rename collection", { showRename = true })
            VellumIconButton(Icons.Outlined.DeleteOutline, "Delete collection", { showDelete = true })
        }
        VellumDivider()

        if (books.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                VellumEmptyState(
                    icon = Icons.Outlined.FolderOpen,
                    title = "Empty collection",
                    message = "Add books from your library to organize them in \"${collection.name}\".",
                    actionLabel = "Add Books",
                    onAction = { showPicker = true },
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(books, key = { it.id }) { book ->
                    BookListItem(
                        book = book,
                        onClick = { onOpenBook(book.id) },
                        onMoreClick = { onRemoveBook(book.id) },
                    )
                    VellumDivider(Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }

    if (showRename) {
        CollectionEditorDialog(
            title = "Edit Collection",
            initialName = collection.name,
            initialDescription = collection.description.orEmpty(),
            onDismiss = { showRename = false },
            onSave = { name, desc -> onRename(name, desc); showRename = false },
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = { showDelete = false },
            containerColor = colors.surface,
            title = { Text("Delete \"${collection.name}\"?", style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
            text = { Text("Books in this collection will stay in your library.", style = VellumTheme.typography.bodyCompact, color = colors.textSecondary) },
            confirmButton = { TextButton(onClick = { showDelete = false; onDelete() }) { Text("Delete", color = colors.error) } },
            dismissButton = { TextButton(onClick = { showDelete = false }) { Text("Cancel", color = colors.textSecondary) } },
        )
    }
    if (showPicker) {
        val existingIds = books.map { it.id }.toSet()
        AlertDialog(
            onDismissRequest = { showPicker = false },
            containerColor = colors.surface,
            title = { Text("Manage Books", style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
            text = {
                LazyColumn(modifier = Modifier.height(300.dp)) {
                    items(allBooks, key = { it.id }) { b ->
                        val inside = b.id in existingIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (inside) onRemoveBook(b.id) else onAddBook(b.id) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = inside, onCheckedChange = { if (inside) onRemoveBook(b.id) else onAddBook(b.id) })
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(b.title, color = colors.textPrimary, style = VellumTheme.typography.bodyCompact, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(b.displayAuthor, color = colors.textSecondary, style = VellumTheme.typography.caption, maxLines = 1)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showPicker = false }) { Text("Done", color = colors.accent) } },
        )
    }
}

@Composable
private fun SmartShelfDetailContent(
    title: String,
    books: List<Book>,
    onBack: () -> Unit,
    onOpenBook: (String) -> Unit,
) {
    val colors = VellumTheme.colors
    Column(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VellumIconButton(Icons.AutoMirrored.Outlined.ArrowBack, "Back", onBack)
            Text(title, style = VellumTheme.typography.screenHeading.copy(fontSize = 21.sp), color = colors.textPrimary)
        }
        VellumDivider()
        if (books.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                VellumEmptyState(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    title = "Nothing here yet",
                    message = "Books matching \"$title\" will appear here automatically.",
                )
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(books, key = { it.id }) { b ->
                    BookListItem(book = b, onClick = { onOpenBook(b.id) }, onMoreClick = { onOpenBook(b.id) })
                    VellumDivider(Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }
}

@Composable
private fun CollectionEditorDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit,
) {
    val colors = VellumTheme.colors
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(title, style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Collection name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description (optional)") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            VellumPrimaryButton(
                text = "Save",
                enabled = name.isNotBlank(),
                onClick = { onSave(name.trim(), description.trim().ifBlank { null }) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) }
        },
    )
}

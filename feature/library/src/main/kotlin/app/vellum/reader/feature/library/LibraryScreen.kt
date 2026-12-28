package app.vellum.reader.feature.library

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewCompact
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.designsystem.VellumBookCover
import app.vellum.reader.core.designsystem.VellumDivider
import app.vellum.reader.core.designsystem.VellumEmptyState
import app.vellum.reader.core.designsystem.VellumFilterChip
import app.vellum.reader.core.designsystem.VellumIconButton
import app.vellum.reader.core.designsystem.VellumPrimaryButton
import app.vellum.reader.core.designsystem.VellumProgressBar
import app.vellum.reader.core.designsystem.VellumSearchField
import app.vellum.reader.core.designsystem.VellumSectionHeader
import app.vellum.reader.core.designsystem.VellumSkeletonBox
import app.vellum.reader.core.designsystem.VellumSpacing
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.BookSortOption
import app.vellum.reader.core.model.LibraryViewMode
import app.vellum.reader.core.model.ReadingStatus
import app.vellum.reader.core.model.SmartShelf
import app.vellum.reader.core.ui.BookGridItem
import app.vellum.reader.core.ui.BookListItem

@Composable
fun LibraryRoute(
    onOpenBook: (String) -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val epubPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            uris.forEach { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION,
                    )
                }
            }
            viewModel.importUris(uris)
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.importFolder(uri)
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LibraryScreenContent(
            state = state,
            onOpenBook = onOpenBook,
            onOpenSettings = onOpenSettings,
            onImportClick = {
                epubPicker.launch(arrayOf("application/epub+zip", "application/octet-stream"))
            },
            onImportFolderClick = { folderPicker.launch(null) },
            onSearchToggle = viewModel::onSearchToggle,
            onSearchQueryChange = viewModel::onSearchQueryChange,
            onSelectShelf = viewModel::onSelectShelf,
            onSetSort = viewModel::onSetSort,
            onSetViewMode = viewModel::onSetViewMode,
            onMoreClick = viewModel::openBookActions,
            onDismissImportProgress = viewModel::dismissImportProgress,
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp),
        )
    }

    state.selectedBookForActions?.let { book ->
        BookActionsSheet(
            book = book,
            collections = state.collections,
            assignedCollectionIds = state.collectionIdsForSelectedBook,
            onDismiss = viewModel::closeBookActions,
            onOpen = {
                viewModel.closeBookActions()
                onOpenBook(book.id)
            },
            onToggleFavorite = { viewModel.toggleFavorite(book) },
            onSetStatus = { viewModel.setReadingStatus(book, it) },
            onToggleCollection = { colId -> viewModel.toggleBookInCollection(book.id, colId) },
            onCreateCollection = { name -> viewModel.createCollectionAndAdd(name, book.id) },
            onViewDetails = { viewModel.openBookDetails(book) },
            onExportAnnotations = {
                viewModel.exportAnnotationsMarkdown(book) { title, markdown ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/markdown"
                        putExtra(Intent.EXTRA_SUBJECT, "$title — Annotations")
                        putExtra(Intent.EXTRA_TEXT, markdown)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Export annotations"))
                }
            },
            onRemove = { deleteCopy -> viewModel.removeBook(book, deleteCopy) },
        )
    }

    state.selectedBookForDetails?.let { book ->
        BookDetailsDialog(
            book = book,
            onDismiss = viewModel::closeBookDetails,
            onOpen = {
                viewModel.closeBookDetails()
                onOpenBook(book.id)
            },
            onSaveMetadata = { update -> viewModel.updateMetadata(book.id, update) },
            onPickCover = { uri, onSaved -> viewModel.importCustomCover(book.id, uri, onSaved) },
        )
    }
}

@Composable
fun LibraryScreenContent(
    state: LibraryUiState,
    onOpenBook: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onImportClick: () -> Unit,
    onImportFolderClick: () -> Unit,
    onSearchToggle: (Boolean) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectShelf: (SmartShelf) -> Unit,
    onSetSort: (BookSortOption) -> Unit,
    onSetViewMode: (LibraryViewMode) -> Unit,
    onMoreClick: (Book) -> Unit,
    onDismissImportProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var importMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .testTag("library_screen"),
    ) {
        // Lightweight Editorial Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = VellumSpacing.screenHorizontal, end = 8.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Vellum",
                    style = VellumTheme.typography.displayHeading.copy(fontSize = 27.sp),
                    color = colors.textPrimary,
                )
            }
            VellumIconButton(
                icon = if (state.isSearchActive) Icons.Outlined.Close else Icons.Outlined.Search,
                contentDescription = if (state.isSearchActive) "Close search" else "Search library",
                onClick = { onSearchToggle(!state.isSearchActive) },
            )
            Box {
                VellumIconButton(
                    icon = Icons.Outlined.Add,
                    contentDescription = "Import EPUB",
                    onClick = { importMenuExpanded = true },
                )
                DropdownMenu(
                    expanded = importMenuExpanded,
                    onDismissRequest = { importMenuExpanded = false },
                    containerColor = colors.surfaceElevated,
                ) {
                    DropdownMenuItem(
                        text = { Text("Import EPUB files", color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = colors.textSecondary) },
                        onClick = {
                            importMenuExpanded = false
                            onImportClick()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Import from folder", color = colors.textPrimary) },
                        leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, null, tint = colors.textSecondary) },
                        onClick = {
                            importMenuExpanded = false
                            onImportFolderClick()
                        },
                    )
                }
            }
            VellumIconButton(
                icon = Icons.Outlined.Settings,
                contentDescription = "Settings",
                onClick = onOpenSettings,
            )
        }

        // Expandable Instant Search Field
        AnimatedVisibility(
            visible = state.isSearchActive,
            enter = if (VellumTheme.reducedMotion) fadeIn() else expandVertically() + fadeIn(),
            exit = if (VellumTheme.reducedMotion) fadeOut() else shrinkVertically() + fadeOut(),
        ) {
            VellumSearchField(
                query = state.searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholder = "Title, author, series, publisher, or tag…",
                modifier = Modifier.padding(
                    start = VellumSpacing.screenHorizontal,
                    end = VellumSpacing.screenHorizontal,
                    bottom = 12.dp,
                ),
            )
        }

        // Active Import Progress Banner
        if (state.importProgress.isImporting || state.importProgress.results.isNotEmpty()) {
            ImportProgressBanner(
                progress = state.importProgress,
                onDismiss = onDismissImportProgress,
                modifier = Modifier.padding(horizontal = VellumSpacing.screenHorizontal, vertical = 6.dp),
            )
        }

        when {
            state.isLoading -> LibraryLoadingSkeleton()
            state.allBooks.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    VellumEmptyState(
                        icon = Icons.AutoMirrored.Outlined.MenuBook,
                        title = "Your bookshelf awaits",
                        message = "Import EPUB 2 or EPUB 3 books from your device. Everything stays offline and private.",
                        actionLabel = "Import EPUB",
                        onAction = onImportClick,
                    )
                }
            }
            else -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isTablet = maxWidth >= 600.dp
                    val horizontalPad = if (isTablet) VellumSpacing.screenHorizontalTablet else VellumSpacing.screenHorizontal
                    val columns = when {
                        maxWidth >= 900.dp && state.viewMode == LibraryViewMode.COMPACT_GRID -> 6
                        maxWidth >= 900.dp -> 4
                        maxWidth >= 600.dp && state.viewMode == LibraryViewMode.COMPACT_GRID -> 5
                        maxWidth >= 600.dp -> 3
                        state.viewMode == LibraryViewMode.COMPACT_GRID -> 3
                        else -> 2
                    }

                    val showEditorialHeader = !state.isSearchActive && state.selectedShelf == SmartShelf.ALL
                    val bookChunks = remember(state.filteredBooks, columns) {
                        state.filteredBooks.chunked(columns)
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 28.dp),
                    ) {
                        // Continue Reading Hero
                        if (showEditorialHeader && state.continueReadingBook != null) {
                            item(key = "continue_reading") {
                                ContinueReadingCard(
                                    book = state.continueReadingBook,
                                    onResume = { onOpenBook(state.continueReadingBook.id) },
                                    onMore = { onMoreClick(state.continueReadingBook) },
                                    modifier = Modifier.padding(
                                        start = horizontalPad,
                                        end = horizontalPad,
                                        top = 6.dp,
                                        bottom = 22.dp,
                                    ),
                                )
                            }
                        }

                        // Recently Added Horizontal Shelf
                        if (showEditorialHeader && state.recentlyAddedBooks.size >= 2) {
                            item(key = "recently_added_header") {
                                VellumSectionHeader(
                                    title = "Recently Added",
                                    modifier = Modifier.padding(horizontal = horizontalPad),
                                )
                                Spacer(Modifier.height(12.dp))
                            }
                            item(key = "recently_added_row") {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = horizontalPad),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    items(state.recentlyAddedBooks, key = { "recent_${it.id}" }) { book ->
                                        RecentBookShelfItem(
                                            book = book,
                                            onClick = { onOpenBook(book.id) },
                                        )
                                    }
                                }
                                Spacer(Modifier.height(26.dp))
                            }
                        }

                        // Filter Chips
                        item(key = "shelf_filters") {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = horizontalPad),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                val shelves = listOf(
                                    SmartShelf.ALL to "All",
                                    SmartShelf.CURRENTLY_READING to "Reading",
                                    SmartShelf.WANT_TO_READ to "Want to Read",
                                    SmartShelf.FINISHED to "Finished",
                                    SmartShelf.FAVORITES to "Favorites",
                                )
                                items(shelves, key = { it.first.name }) { (shelf, label) ->
                                    val count = when (shelf) {
                                        SmartShelf.ALL -> state.allBooks.size
                                        SmartShelf.CURRENTLY_READING -> state.allBooks.count { it.readingStatus == ReadingStatus.CURRENTLY_READING }
                                        SmartShelf.WANT_TO_READ -> state.allBooks.count { it.readingStatus == ReadingStatus.WANT_TO_READ }
                                        SmartShelf.FINISHED -> state.allBooks.count { it.readingStatus == ReadingStatus.FINISHED }
                                        SmartShelf.FAVORITES -> state.allBooks.count { it.isFavorite }
                                        else -> null
                                    }
                                    VellumFilterChip(
                                        label = label,
                                        selected = state.selectedShelf == shelf,
                                        onClick = { onSelectShelf(shelf) },
                                        count = count,
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                        }

                        // Library Toolbar: Count + Sort + View Mode Switch
                        item(key = "toolbar") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = horizontalPad, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${state.filteredBooks.size} ${if (state.filteredBooks.size == 1) "volume" else "volumes"}",
                                    style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                Box {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { sortMenuExpanded = true }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.Sort,
                                            contentDescription = "Sort books",
                                            tint = colors.textSecondary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = sortLabel(state.sortOption),
                                            style = VellumTheme.typography.metadata,
                                            color = colors.textSecondary,
                                        )
                                        Icon(
                                            imageVector = if (state.sortAscending) Icons.Outlined.ArrowUpward else Icons.Outlined.ArrowDownward,
                                            contentDescription = null,
                                            tint = colors.textTertiary,
                                            modifier = Modifier.size(13.dp),
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = sortMenuExpanded,
                                        onDismissRequest = { sortMenuExpanded = false },
                                        containerColor = colors.surfaceElevated,
                                    ) {
                                        BookSortOption.entries.forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(sortLabel(option), color = colors.textPrimary) },
                                                trailingIcon = if (state.sortOption == option) {
                                                    { Icon(Icons.Outlined.Check, null, tint = colors.accent, modifier = Modifier.size(18.dp)) }
                                                } else null,
                                                onClick = {
                                                    sortMenuExpanded = false
                                                    onSetSort(option)
                                                },
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                                VellumIconButton(
                                    icon = when (state.viewMode) {
                                        LibraryViewMode.COMFORTABLE_GRID -> Icons.Outlined.GridView
                                        LibraryViewMode.COMPACT_GRID -> Icons.Outlined.ViewCompact
                                        LibraryViewMode.LIST -> Icons.AutoMirrored.Outlined.ViewList
                                    },
                                    contentDescription = "Switch library view mode",
                                    size = 20.dp,
                                    onClick = {
                                        val next = when (state.viewMode) {
                                            LibraryViewMode.COMFORTABLE_GRID -> LibraryViewMode.COMPACT_GRID
                                            LibraryViewMode.COMPACT_GRID -> LibraryViewMode.LIST
                                            LibraryViewMode.LIST -> LibraryViewMode.COMFORTABLE_GRID
                                        }
                                        onSetViewMode(next)
                                    },
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                        }

                        if (state.filteredBooks.isEmpty()) {
                            item(key = "empty_filtered") {
                                VellumEmptyState(
                                    icon = Icons.Outlined.Search,
                                    title = "No matching books",
                                    message = if (state.searchQuery.isNotBlank()) {
                                        "No books matched \"${state.searchQuery}\". Try another title, author, or tag."
                                    } else {
                                        "There are no books on this shelf yet."
                                    },
                                    actionLabel = if (state.searchQuery.isNotBlank()) "Clear search" else "Show all books",
                                    onAction = {
                                        if (state.searchQuery.isNotBlank()) onSearchQueryChange("")
                                        else onSelectShelf(SmartShelf.ALL)
                                    },
                                )
                            }
                        } else if (state.viewMode == LibraryViewMode.LIST) {
                            items(state.filteredBooks, key = { "list_${it.id}" }) { book ->
                                BookListItem(
                                    book = book,
                                    onClick = { onOpenBook(book.id) },
                                    onMoreClick = { onMoreClick(book) },
                                )
                                VellumDivider(modifier = Modifier.padding(start = 90.dp, end = VellumSpacing.screenHorizontal))
                            }
                        } else {
                            val compact = state.viewMode == LibraryViewMode.COMPACT_GRID
                            val spacing = if (compact) 12.dp else 18.dp
                            items(bookChunks.size, key = { "row_$it" }) { rowIndex ->
                                val rowBooks = bookChunks[rowIndex]
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = horizontalPad)
                                        .padding(bottom = if (compact) 18.dp else 24.dp),
                                    horizontalArrangement = Arrangement.spacedBy(spacing),
                                ) {
                                    rowBooks.forEach { book ->
                                        BookGridItem(
                                            book = book,
                                            compact = compact,
                                            onClick = { onOpenBook(book.id) },
                                            onMoreClick = { onMoreClick(book) },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    repeat(columns - rowBooks.size) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ContinueReadingCard(
    book: Book,
    onResume: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    Surface(
        onClick = onResume,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        tonalElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            VellumBookCover(
                title = book.title,
                author = book.displayAuthor,
                coverPath = book.coverPath,
                modifier = Modifier.width(86.dp),
                cornerRadius = 5.dp,
                elevation = 6.dp,
            )
            Spacer(Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "CONTINUE READING",
                    style = VellumTheme.typography.overline,
                    color = colors.accent,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = book.title,
                    style = VellumTheme.typography.bookTitle.copy(fontSize = 18.sp, lineHeight = 23.sp),
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = book.displayAuthor,
                    style = VellumTheme.typography.authorName,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
                VellumProgressBar(progress = book.progress, height = 3.5.dp)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = buildString {
                            append("${book.progressPercent}%")
                            book.lastOpenedEpochMs?.let {
                                append(" · ")
                                append(FormatUtils.formatRelativeTime(it))
                            }
                        },
                        style = VellumTheme.typography.caption.copy(fontSize = 11.5.sp),
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "Resume",
                        style = VellumTheme.typography.metadata.copy(
                            color = colors.accent,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun RecentBookShelfItem(
    book: Book,
    onClick: () -> Unit,
) {
    val colors = VellumTheme.colors
    Column(
        modifier = Modifier
            .width(102.dp)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick),
    ) {
        VellumBookCover(
            title = book.title,
            author = book.displayAuthor,
            coverPath = book.coverPath,
            progress = if (book.progress > 0f) book.progress else null,
            modifier = Modifier.fillMaxWidth(),
            elevation = 3.dp,
        )
        Spacer(Modifier.height(7.dp))
        Text(
            text = book.title,
            style = VellumTheme.typography.bookTitleCompact.copy(fontSize = 12.5.sp, lineHeight = 16.sp),
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = book.displayAuthor,
            style = VellumTheme.typography.caption.copy(fontSize = 11.sp),
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LibraryLoadingSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = VellumSpacing.screenHorizontal, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        VellumSkeletonBox(modifier = Modifier.fillMaxWidth().height(152.dp), cornerRadius = 14.dp)
        VellumSkeletonBox(modifier = Modifier.width(140.dp).height(18.dp), cornerRadius = 4.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(2) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VellumSkeletonBox(modifier = Modifier.fillMaxWidth().height(210.dp), cornerRadius = 6.dp)
                    VellumSkeletonBox(modifier = Modifier.fillMaxWidth(0.8f).height(14.dp), cornerRadius = 4.dp)
                    VellumSkeletonBox(modifier = Modifier.fillMaxWidth(0.5f).height(12.dp), cornerRadius = 4.dp)
                }
            }
        }
    }
}

private fun sortLabel(option: BookSortOption): String = when (option) {
    BookSortOption.RECENTLY_OPENED -> "Last read"
    BookSortOption.RECENTLY_ADDED -> "Date added"
    BookSortOption.TITLE -> "Title"
    BookSortOption.AUTHOR -> "Author"
    BookSortOption.PROGRESS -> "Progress"
    BookSortOption.PUBLICATION_DATE -> "Published"
}

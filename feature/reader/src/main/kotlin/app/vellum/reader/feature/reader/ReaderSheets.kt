package app.vellum.reader.feature.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.designsystem.VellumDivider
import app.vellum.reader.core.designsystem.VellumEmptyState
import app.vellum.reader.core.designsystem.VellumFilterChip
import app.vellum.reader.core.designsystem.VellumIconButton
import app.vellum.reader.core.designsystem.VellumPrimaryButton
import app.vellum.reader.core.designsystem.VellumSearchField
import app.vellum.reader.core.designsystem.VellumSecondaryButton
import app.vellum.reader.core.designsystem.VellumSliderRow
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.model.Bookmark
import app.vellum.reader.core.model.DictionaryEntry
import app.vellum.reader.core.model.DictionarySource
import app.vellum.reader.core.model.Highlight
import app.vellum.reader.core.model.HighlightColor
import app.vellum.reader.core.model.InBookSearchResult
import app.vellum.reader.core.model.Note
import app.vellum.reader.core.model.TocItem
import app.vellum.reader.feature.tts.TtsPlaybackState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TocSheet(
    toc: List<TocItem>,
    currentChapterIndex: Int,
    onSelectChapter: (TocItem) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VellumTheme.colors
    val flatItems = remember(toc) { flattenForDisplay(toc) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = "Table of Contents",
                style = VellumTheme.typography.bookTitle.copy(fontSize = 19.sp),
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            VellumDivider()
            if (flatItems.isEmpty()) {
                VellumEmptyState(
                    icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                    title = "No chapters listed",
                    message = "This publication does not include a table of contents.",
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 460.dp)) {
                    itemsIndexed(flatItems, key = { idx, item -> "${item.href}_$idx" }) { _, item ->
                        val active = item.chapterIndex == currentChapterIndex
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectChapter(item) }
                                .background(if (active) colors.accentContainer.copy(alpha = 0.55f) else Color.Transparent)
                                .padding(
                                    start = (20 + item.level.coerceAtMost(3) * 18).dp,
                                    end = 20.dp,
                                    top = 13.dp,
                                    bottom = 13.dp,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (active) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent),
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(
                                text = item.title,
                                style = VellumTheme.typography.bodyCompact.copy(
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = if (active) colors.accent else colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        VellumDivider(Modifier.padding(start = 20.dp, end = 20.dp), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

private fun flattenForDisplay(items: List<TocItem>): List<TocItem> = buildList {
    items.forEach { item ->
        add(item)
        if (item.children.isNotEmpty()) addAll(flattenForDisplay(item.children))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InBookSearchSheet(
    query: String,
    isSearching: Boolean,
    results: List<InBookSearchResult>,
    activeIndex: Int,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onStep: (Int) -> Unit,
    onSelectResult: (Int, InBookSearchResult) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VellumTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Text(
                text = "Search in Book",
                style = VellumTheme.typography.bookTitle.copy(fontSize = 19.sp),
                color = colors.textPrimary,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
            )
            VellumSearchField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = onSearch,
                placeholder = "Find a phrase or name (min 2 chars)…",
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = when {
                        isSearching -> "Searching publication…"
                        results.isNotEmpty() -> "${activeIndex + 1} of ${results.size} matches"
                        query.length >= 2 -> "No matches found"
                        else -> "Works completely offline"
                    },
                    style = VellumTheme.typography.caption,
                    color = colors.textSecondary,
                )
                if (results.isNotEmpty()) {
                    Row {
                        VellumIconButton(Icons.Outlined.ChevronLeft, "Previous match", { onStep(-1) }, size = 20.dp)
                        VellumIconButton(Icons.Outlined.ChevronRight, "Next match", { onStep(1) }, size = 20.dp)
                    }
                } else {
                    TextButton(onClick = onSearch, enabled = query.length >= 2) {
                        Text("Search", color = colors.accent)
                    }
                }
            }
            VellumDivider()
            if (isSearching) {
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent, strokeWidth = 2.5.dp)
                }
            } else if (results.isEmpty()) {
                VellumEmptyState(
                    icon = Icons.Outlined.Search,
                    title = if (query.length >= 2) "No results for \"$query\"" else "Search every chapter",
                    message = "Enter a word or phrase and tap Search to scan the entire publication locally.",
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 380.dp)) {
                    itemsIndexed(results, key = { _, r -> r.id }) { idx, result ->
                        val active = idx == activeIndex
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) colors.accentContainer.copy(alpha = 0.5f) else Color.Transparent)
                                .clickable { onSelectResult(idx, result) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = result.chapterTitle ?: "Chapter ${result.chapterIndex + 1}",
                                    style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("${(result.progress * 100).toInt()}%", style = VellumTheme.typography.caption, color = colors.textTertiary)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = buildAnnotatedString {
                                    append(result.snippetBefore)
                                    withStyle(SpanStyle(background = colors.accentContainer, color = colors.textPrimary, fontWeight = FontWeight.SemiBold)) {
                                        append(result.matchedText)
                                    }
                                    append(result.snippetAfter)
                                },
                                style = VellumTheme.typography.bodyCompact.copy(fontSize = 13.sp),
                                color = colors.textSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        VellumDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotationsSheet(
    bookmarks: List<Bookmark>,
    highlights: List<Highlight>,
    notes: List<Note>,
    onJumpToLocator: (String) -> Unit,
    onRenameBookmark: (String, String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onRecolorHighlight: (String, HighlightColor) -> Unit,
    onUpdateHighlightNote: (String, String?) -> Unit,
    onDeleteHighlight: (String) -> Unit,
    onSaveNote: (String?, String?, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onExportMarkdown: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VellumTheme.colors
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingBookmark by remember { mutableStateOf<Bookmark?>(null) }
    var editingNote by remember { mutableStateOf<Note?>(null) }
    var showNewNoteDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Notebook", style = VellumTheme.typography.bookTitle.copy(fontSize = 19.sp), color = colors.textPrimary, modifier = Modifier.weight(1f))
                VellumIconButton(Icons.Outlined.Share, "Export annotations", onExportMarkdown, size = 20.dp)
                VellumIconButton(Icons.Outlined.Add, "New note", { showNewNoteDialog = true }, size = 22.dp)
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                VellumFilterChip("Bookmarks", selectedTab == 0, { selectedTab = 0 }, count = bookmarks.size, modifier = Modifier.weight(1f))
                VellumFilterChip("Highlights", selectedTab == 1, { selectedTab = 1 }, count = highlights.size, modifier = Modifier.weight(1f))
                VellumFilterChip("Notes", selectedTab == 2, { selectedTab = 2 }, count = notes.size, modifier = Modifier.weight(1f))
            }
            VellumDivider()

            when (selectedTab) {
                0 -> {
                    if (bookmarks.isEmpty()) {
                        VellumEmptyState(Icons.Outlined.BookmarkBorder, "No bookmarks yet", "Tap the bookmark icon while reading to save your place.")
                    } else {
                        LazyColumn(Modifier.heightIn(max = 400.dp)) {
                            items(bookmarks, key = { it.id }) { bm ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJumpToLocator(bm.locatorJson) }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(bm.title, style = VellumTheme.typography.bodyCompact.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                                        Text("${bm.chapterTitle ?: "Passage"} · ${(bm.progress * 100).toInt()}%", style = VellumTheme.typography.caption, color = colors.textSecondary)
                                    }
                                    VellumIconButton(Icons.Outlined.Edit, "Rename", { editingBookmark = bm }, size = 18.dp)
                                    VellumIconButton(Icons.Outlined.DeleteOutline, "Delete", { onDeleteBookmark(bm.id) }, size = 18.dp)
                                }
                                VellumDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp)
                            }
                        }
                    }
                }
                1 -> {
                    if (highlights.isEmpty()) {
                        VellumEmptyState(Icons.Outlined.Edit, "No highlights yet", "Long-press any passage while reading to highlight it in warm ink tones.")
                    } else {
                        LazyColumn(Modifier.heightIn(max = 400.dp)) {
                            items(highlights, key = { it.id }) { hl ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onJumpToLocator(hl.locatorJson) }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(44.dp)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(Color(if (colors.isDark) hl.color.darkHex else hl.color.hex)),
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text("“${hl.text}”", style = VellumTheme.typography.bodyCompact.copy(fontStyle = FontStyle.Italic), color = colors.textPrimary, maxLines = 3, overflow = TextOverflow.Ellipsis)
                                            if (!hl.note.isNullOrBlank()) {
                                                Spacer(Modifier.height(3.dp))
                                                Text(hl.note!!, style = VellumTheme.typography.caption, color = colors.textSecondary)
                                            }
                                            Text("${hl.chapterTitle ?: "Passage"} · ${(hl.progress * 100).toInt()}%", style = VellumTheme.typography.caption.copy(fontSize = 11.sp), color = colors.textTertiary)
                                        }
                                        VellumIconButton(Icons.Outlined.DeleteOutline, "Delete highlight", { onDeleteHighlight(hl.id) }, size = 18.dp)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(start = 14.dp)) {
                                        HighlightColor.entries.forEach { c ->
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(if (colors.isDark) c.darkHex else c.hex))
                                                    .border(if (hl.color == c) 1.5.dp else 0.5.dp, if (hl.color == c) colors.textPrimary else colors.divider, CircleShape)
                                                    .clickable { onRecolorHighlight(hl.id, c) },
                                            )
                                        }
                                    }
                                }
                                VellumDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp)
                            }
                        }
                    }
                }
                2 -> {
                    if (notes.isEmpty()) {
                        VellumEmptyState(Icons.Outlined.Edit, "No notes yet", "Capture reflections, character maps, or research thoughts.", actionLabel = "Add Note", onAction = { showNewNoteDialog = true })
                    } else {
                        LazyColumn(Modifier.heightIn(max = 400.dp)) {
                            items(notes, key = { it.id }) { note ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingNote = note }
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                ) {
                                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Text(note.title ?: note.chapterTitle ?: "Note", style = VellumTheme.typography.bodyCompact.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary, modifier = Modifier.weight(1f))
                                        VellumIconButton(Icons.Outlined.DeleteOutline, "Delete note", { onDeleteNote(note.id) }, size = 18.dp)
                                    }
                                    if (!note.quoteText.isNullOrBlank()) {
                                        Text("“${note.quoteText}”", style = VellumTheme.typography.caption.copy(fontStyle = FontStyle.Italic), color = colors.textTertiary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(note.content, style = VellumTheme.typography.bodyCompact, color = colors.textSecondary, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(2.dp))
                                    Text(FormatUtils.formatDate(note.updatedAtEpochMs), style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp), color = colors.textTertiary)
                                }
                                VellumDivider(Modifier.padding(horizontal = 20.dp), thickness = 0.5.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    editingBookmark?.let { bm ->
        var text by remember(bm) { mutableStateOf(bm.title) }
        AlertDialog(
            onDismissRequest = { editingBookmark = null },
            containerColor = colors.surface,
            title = { Text("Rename Bookmark", style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                VellumPrimaryButton("Save", onClick = { onRenameBookmark(bm.id, text); editingBookmark = null })
            },
            dismissButton = { TextButton(onClick = { editingBookmark = null }) { Text("Cancel", color = colors.textSecondary) } },
        )
    }

    if (showNewNoteDialog || editingNote != null) {
        val current = editingNote
        var title by remember(current) { mutableStateOf(current?.title.orEmpty()) }
        var body by remember(current) { mutableStateOf(current?.content.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNewNoteDialog = false; editingNote = null },
            containerColor = colors.surface,
            title = { Text(if (current == null) "New Note" else "Edit Note", style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Your note") }, minLines = 3, maxLines = 6, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                VellumPrimaryButton("Save", enabled = body.isNotBlank(), onClick = {
                    onSaveNote(current?.id, title, body)
                    showNewNoteDialog = false
                    editingNote = null
                })
            },
            dismissButton = { TextButton(onClick = { showNewNoteDialog = false; editingNote = null }) { Text("Cancel", color = colors.textSecondary) } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DictionarySheet(
    entry: DictionaryEntry?,
    isLoading: Boolean,
    onlineEnabled: Boolean,
    onSaveVocabulary: (DictionaryEntry) -> Unit,
    onLookupWikipedia: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VellumTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isLoading) {
                Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = colors.accent, strokeWidth = 2.5.dp)
                }
            } else if (entry == null || entry.source == DictionarySource.NOT_FOUND) {
                VellumEmptyState(
                    icon = Icons.AutoMirrored.Outlined.MenuBook,
                    title = entry?.word?.replaceFirstChar { it.uppercase() } ?: "Word lookup",
                    message = if (onlineEnabled) {
                        "No definition was found offline or online. You can look it up on Wikipedia."
                    } else {
                        "Not in the built-in offline dictionary. You can enable optional online lookup in Settings or open Wikipedia."
                    },
                    actionLabel = entry?.word?.let { "Search Wikipedia" },
                    onAction = { entry?.word?.let(onLookupWikipedia) },
                )
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(entry.word.replaceFirstChar { it.uppercase() }, style = VellumTheme.typography.screenHeading, color = colors.textPrimary)
                    Text(
                        text = if (entry.source == DictionarySource.OFFLINE_BUILT_IN) "Offline" else "Online",
                        style = VellumTheme.typography.metadata,
                        color = if (entry.source == DictionarySource.OFFLINE_BUILT_IN) colors.success else colors.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.surfaceElevated)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    entry.phonetic?.let { Text(it, style = VellumTheme.typography.bodyCompact, color = colors.textSecondary) }
                    entry.partOfSpeech?.let { Text(it, style = VellumTheme.typography.bodyCompact.copy(fontStyle = FontStyle.Italic), color = colors.accent) }
                }
                VellumDivider()
                entry.definitions.forEachIndexed { idx, def ->
                    Text("${idx + 1}. $def", style = VellumTheme.typography.body, color = colors.textPrimary)
                }
                entry.example?.let { ex ->
                    Text("“$ex”", style = VellumTheme.typography.bodyCompact.copy(fontStyle = FontStyle.Italic), color = colors.textSecondary)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VellumPrimaryButton("Save to Vocabulary", onClick = { onSaveVocabulary(entry) }, modifier = Modifier.weight(1f))
                    VellumSecondaryButton("Wikipedia", leadingIcon = Icons.Outlined.Public, onClick = { onLookupWikipedia(entry.word) })
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TtsPlayerSheet(
    ttsState: TtsPlaybackState,
    onStartOrToggle: () -> Unit,
    onPrevParagraph: () -> Unit,
    onNextParagraph: () -> Unit,
    onStop: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onVoiceChange: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = VellumTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = colors.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Read Aloud", style = VellumTheme.typography.bookTitle.copy(fontSize = 19.sp), color = colors.textPrimary)
            if (ttsState.error != null) {
                Text(ttsState.error!!, style = VellumTheme.typography.caption, color = colors.error)
            }
            // Currently narrated paragraph card
            Surface(
                color = colors.surfaceElevated,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = ttsState.chapterTitle.ifBlank { "Ready to narrate" },
                        style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.accent,
                    )
                    Text(
                        text = ttsState.currentParagraphText.ifBlank {
                            "Press Play to begin reading this chapter aloud with background playback and lock-screen controls."
                        },
                        style = VellumTheme.typography.readingContent.copy(fontSize = 14.5.sp, lineHeight = 22.sp),
                        color = colors.textPrimary,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (ttsState.paragraphs.isNotEmpty()) {
                        Text(
                            text = "Paragraph ${ttsState.currentParagraphIndex + 1} of ${ttsState.paragraphs.size}",
                            style = VellumTheme.typography.caption,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
            // Transport Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                VellumIconButton(Icons.Outlined.Stop, "Stop narration", onStop, size = 24.dp)
                Spacer(Modifier.width(12.dp))
                VellumIconButton(Icons.Outlined.SkipPrevious, "Previous paragraph", onPrevParagraph, size = 30.dp)
                Spacer(Modifier.width(12.dp))
                Surface(
                    onClick = onStartOrToggle,
                    shape = CircleShape,
                    color = colors.accent,
                    modifier = Modifier.size(60.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (ttsState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = if (ttsState.isPlaying) "Pause" else "Play",
                            tint = colors.onPrimary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                VellumIconButton(Icons.Outlined.SkipNext, "Next paragraph", onNextParagraph, size = 30.dp)
            }
            VellumSliderRow(
                label = "Narration Speed",
                valueText = "${String.format("%.2f", ttsState.speed)}×",
                value = ttsState.speed,
                onValueChange = onSpeedChange,
                valueRange = 0.6f..2.2f,
            )
            if (ttsState.availableVoices.isNotEmpty()) {
                Text("Offline Voices", style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.textSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ttsState.availableVoices.take(8)) { voice ->
                        VellumFilterChip(
                            label = voice.substringAfterLast('-').take(16),
                            selected = ttsState.selectedVoiceName == voice,
                            onClick = { onVoiceChange(voice) },
                        )
                    }
                }
            }
        }
    }
}

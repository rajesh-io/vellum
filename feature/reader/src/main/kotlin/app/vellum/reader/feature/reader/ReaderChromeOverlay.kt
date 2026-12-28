package app.vellum.reader.feature.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.FormatSize
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.designsystem.VellumProgressBar
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.model.HighlightColor
import app.vellum.reader.feature.tts.TtsPlaybackState

@Composable
fun ReaderPersistentHeaderFooter(
    state: ReaderUiState,
    readerTextColor: Color,
    topPaddingDp: Int = 10,
    bottomPaddingDp: Int = 8,
    modifier: Modifier = Modifier,
) {
    val prefs = state.preferences
    val subtleColor = readerTextColor.copy(alpha = 0.50f)
    Column(modifier = modifier.fillMaxWidth()) {
        if (prefs.showHeader && !state.controlsVisible) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = topPaddingDp.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (prefs.showChapterTitle) {
                        state.currentChapterTitle ?: state.book?.title.orEmpty()
                    } else "",
                    style = VellumTheme.typography.caption.copy(fontSize = 11.sp),
                    color = subtleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (prefs.showClock) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = FormatUtils.formatClock(),
                        style = VellumTheme.typography.caption.copy(fontSize = 11.sp),
                        color = subtleColor,
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        if (prefs.showFooter && !state.controlsVisible) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = bottomPaddingDp.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (prefs.showPageNumber && state.totalPositions > 0) {
                            val pos = state.currentPosition.coerceAtLeast(1)
                            "Pos $pos of ${state.totalPositions}"
                        } else "",
                        style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp),
                        color = subtleColor,
                    )
                    Text(
                        text = if (prefs.showProgressPercentage) "${(state.progress * 100).toInt()}%" else "",
                        style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp),
                        color = subtleColor,
                    )
                }
                Spacer(Modifier.height(5.dp))
                VellumProgressBar(
                    progress = state.progress,
                    height = 2.dp,
                    trackColor = readerTextColor.copy(alpha = 0.12f),
                    fillColor = readerTextColor.copy(alpha = 0.42f),
                )
            }
        }
    }
}

@Composable
fun ReaderTopControlsBar(
    visible: Boolean,
    title: String,
    chapterTitle: String?,
    isBookmarked: Boolean,
    onBack: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenTts: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenToc: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    val reduced = VellumTheme.reducedMotion
    AnimatedVisibility(
        visible = visible,
        enter = if (reduced) fadeIn() else slideInVertically { -it } + fadeIn(),
        exit = if (reduced) fadeOut() else slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            color = colors.surface.copy(alpha = 0.96f),
            tonalElevation = 2.dp,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to library", tint = colors.textPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = VellumTheme.typography.bookTitleCompact.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (!chapterTitle.isNullOrBlank()) {
                            Text(
                                text = chapterTitle,
                                style = VellumTheme.typography.caption.copy(fontSize = 11.5.sp),
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    IconButton(onClick = onOpenTts, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Outlined.Headphones, "Read aloud", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
                    }
                    IconButton(onClick = onOpenSearch, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Outlined.Search, "Search in book", tint = colors.textPrimary, modifier = Modifier.size(21.dp))
                    }
                    IconButton(onClick = onToggleBookmark, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove bookmark" else "Add bookmark",
                            tint = if (isBookmarked) colors.accent else colors.textPrimary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }
                HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ReaderBottomControlsBar(
    visible: Boolean,
    progress: Float,
    currentChapterTitle: String?,
    currentPosition: Int,
    totalPositions: Int,
    onSeekProgression: (Float) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onOpenToc: () -> Unit,
    onOpenAnnotations: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    val reduced = VellumTheme.reducedMotion
    var scrubbing by remember(progress) { mutableFloatStateOf(progress) }

    AnimatedVisibility(
        visible = visible,
        enter = if (reduced) fadeIn() else slideInVertically { it } + fadeIn(),
        exit = if (reduced) fadeOut() else slideOutVertically { it } + fadeOut(),
        modifier = modifier,
    ) {
        Surface(
            color = colors.surface.copy(alpha = 0.96f),
            tonalElevation = 2.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = currentChapterTitle ?: "Reading",
                            style = VellumTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = buildString {
                                append("${(scrubbing * 100).toInt()}%")
                                if (totalPositions > 0) append(" · $currentPosition/$totalPositions")
                            },
                            style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onPrevChapter, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Outlined.ChevronLeft, "Previous chapter", tint = colors.textPrimary)
                        }
                        Slider(
                            value = scrubbing.coerceIn(0f, 1f),
                            onValueChange = { scrubbing = it },
                            onValueChangeFinished = { onSeekProgression(scrubbing) },
                            colors = SliderDefaults.colors(
                                thumbColor = colors.accent,
                                activeTrackColor = colors.accent,
                                inactiveTrackColor = colors.surfaceVariant,
                            ),
                            thumb = {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                        .border(2.dp, colors.surface, CircleShape),
                                )
                            },
                            track = { sliderState ->
                                SliderDefaults.Track(
                                    sliderState = sliderState,
                                    modifier = Modifier.height(3.5.dp),
                                    colors = SliderDefaults.colors(
                                        activeTrackColor = colors.accent,
                                        inactiveTrackColor = colors.surfaceVariant,
                                    ),
                                    drawStopIndicator = null,
                                    thumbTrackGapSize = 0.dp,
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = onNextChapter, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Outlined.ChevronRight, "Next chapter", tint = colors.textPrimary)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ReaderQuickAction(
                            icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                            label = "Contents",
                            onClick = onOpenToc,
                        )
                        ReaderQuickAction(
                            icon = Icons.Outlined.EditNote,
                            label = "Notes",
                            onClick = onOpenAnnotations,
                        )
                        ReaderQuickAction(
                            icon = Icons.Outlined.FormatSize,
                            label = "Appearance",
                            onClick = onOpenSettings,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderQuickAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = VellumTheme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = label, tint = colors.textPrimary, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(3.dp))
        Text(
            text = label,
            style = VellumTheme.typography.metadata.copy(fontSize = 11.sp),
            color = colors.textSecondary,
        )
    }
}

@Composable
fun TextSelectionActionBar(
    selection: PendingSelection,
    onHighlight: (HighlightColor) -> Unit,
    onAddNote: () -> Unit,
    onDefine: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onTranslate: () -> Unit,
    onWikipedia: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceElevated,
        shadowElevation = 8.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "“${selection.text}”",
                    style = VellumTheme.typography.caption.copy(fontWeight = FontWeight.Medium),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Close, "Dismiss", tint = colors.textSecondary, modifier = Modifier.size(16.dp))
                }
            }
            // 5 Warm Highlight Color Swatches
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HighlightColor.entries.forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color(if (colors.isDark) color.darkHex else color.hex))
                            .border(1.dp, colors.divider, CircleShape)
                            .clickable { onHighlight(color) },
                    )
                }
                Text(
                    text = "Note",
                    style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(colors.accentContainer)
                        .clickable(onClick = onAddNote)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                )
            }
            HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                SelectionToolIcon(Icons.AutoMirrored.Outlined.MenuBook, "Define", onDefine)
                SelectionToolIcon(Icons.Outlined.ContentCopy, "Copy", onCopy)
                SelectionToolIcon(Icons.Outlined.Share, "Share", onShare)
                SelectionToolIcon(Icons.Outlined.Translate, "Translate", onTranslate)
                SelectionToolIcon(Icons.Outlined.Public, "Wiki", onWikipedia)
            }
        }
    }
}

@Composable
private fun SelectionToolIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val colors = VellumTheme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = colors.textPrimary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp), color = colors.textSecondary)
    }
}

@Composable
fun TtsMiniPlayerBar(
    ttsState: TtsPlaybackState,
    onTogglePlayPause: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    if (!ttsState.isActive) return
    Surface(
        onClick = onOpenFullPlayer,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceElevated,
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onTogglePlayPause, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = if (ttsState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (ttsState.isPlaying) "Pause narration" else "Resume narration",
                    tint = colors.accent,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = ttsState.chapterTitle.ifBlank { "Read Aloud" },
                    style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = ttsState.currentParagraphText.ifBlank { "Paragraph ${ttsState.currentParagraphIndex + 1}" },
                    style = VellumTheme.typography.caption.copy(fontSize = 11.sp),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = "${String.format("%.1f", ttsState.speed)}×",
                style = VellumTheme.typography.metadata,
                color = colors.textSecondary,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            IconButton(onClick = onStop, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Outlined.Close, "Stop narration", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

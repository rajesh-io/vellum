package app.vellum.reader.core.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.designsystem.VellumBookCover
import app.vellum.reader.core.designsystem.VellumProgressBar
import app.vellum.reader.core.designsystem.VellumSpacing
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.ReadingStatus

@Composable
fun BookGridItem(
    book: Book,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colors = VellumTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(bottom = 4.dp),
    ) {
        Box {
            VellumBookCover(
                title = book.title,
                author = book.displayAuthor,
                coverPath = book.coverPath,
                progress = if (book.progress > 0f) book.progress else null,
                modifier = Modifier.fillMaxWidth(),
                elevation = if (compact) 2.dp else 4.dp,
            )
            if (book.isFavorite) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(colors.surface.copy(alpha = 0.88f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = "Favorite",
                        tint = colors.accent,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(if (compact) 6.dp else 9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = book.title,
                    style = if (compact) {
                        VellumTheme.typography.bookTitleCompact.copy(fontSize = 12.5.sp, lineHeight = 16.sp)
                    } else {
                        VellumTheme.typography.bookTitleCompact
                    },
                    color = colors.textPrimary,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = book.displayAuthor,
                    style = VellumTheme.typography.caption.copy(fontSize = if (compact) 11.sp else 12.sp),
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!compact && book.progress > 0f) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (book.readingStatus == ReadingStatus.FINISHED) "Finished" else "${book.progressPercent}% read",
                        style = VellumTheme.typography.metadata.copy(fontSize = 11.sp),
                        color = if (book.readingStatus == ReadingStatus.FINISHED) colors.success else colors.textTertiary,
                    )
                }
            }
            if (!compact) {
                IconButton(
                    onClick = onMoreClick,
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreVert,
                        contentDescription = "More options for ${book.title}",
                        tint = colors.textTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun BookListItem(
    book: Book,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = VellumSpacing.screenHorizontal, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        VellumBookCover(
            title = book.title,
            author = book.displayAuthor,
            coverPath = book.coverPath,
            modifier = Modifier.width(56.dp),
            cornerRadius = 4.dp,
            elevation = 2.dp,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = book.title,
                    style = VellumTheme.typography.bookTitle.copy(fontSize = 15.5.sp, lineHeight = 20.sp),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (book.isFavorite) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.Favorite,
                        contentDescription = "Favorite",
                        tint = colors.accent,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = book.displayAuthor,
                style = VellumTheme.typography.authorName,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!book.series.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                val idxText = book.seriesIndex?.let {
                    if (it % 1.0 == 0.0) " · #${it.toInt()}" else " · #$it"
                }.orEmpty()
                Text(
                    text = "${book.series}$idxText",
                    style = VellumTheme.typography.caption.copy(fontSize = 11.5.sp),
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (book.progress > 0f) {
                    VellumProgressBar(
                        progress = book.progress,
                        modifier = Modifier.weight(1f),
                        height = 3.dp,
                    )
                    Text(
                        text = if (book.readingStatus == ReadingStatus.FINISHED) "Finished" else "${book.progressPercent}%",
                        style = VellumTheme.typography.metadata.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (book.readingStatus == ReadingStatus.FINISHED) colors.success else colors.textSecondary,
                    )
                } else {
                    Text(
                        text = when (book.readingStatus) {
                            ReadingStatus.FINISHED -> "Finished"
                            ReadingStatus.CURRENTLY_READING -> "Reading"
                            ReadingStatus.WANT_TO_READ -> "Want to read"
                        } + " · " + FormatUtils.formatFileSize(book.fileSizeBytes),
                        style = VellumTheme.typography.caption.copy(fontSize = 11.5.sp),
                        color = colors.textTertiary,
                    )
                }
            }
        }
        Spacer(Modifier.width(4.dp))
        IconButton(
            onClick = onMoreClick,
            modifier = Modifier.size(VellumSpacing.minTouchTarget),
        ) {
            Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = "More actions for ${book.title}",
                tint = colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun ReadingStatusBadge(
    status: ReadingStatus,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    val (label, bg, fg) = when (status) {
        ReadingStatus.CURRENTLY_READING -> Triple("Reading", colors.accentContainer, colors.accent)
        ReadingStatus.FINISHED -> Triple("Finished", colors.success.copy(alpha = 0.14f), colors.success)
        ReadingStatus.WANT_TO_READ -> Triple("Want to Read", colors.surfaceElevated, colors.textSecondary)
    }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 9.dp, vertical = 4.dp),
    ) {
        Text(
            text = label,
            style = VellumTheme.typography.metadata.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = fg,
        )
    }
}

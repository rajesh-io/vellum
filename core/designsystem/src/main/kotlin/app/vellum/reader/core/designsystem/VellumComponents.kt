package app.vellum.reader.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import java.io.File
import kotlin.math.abs

/**
 * Editorial book cover with authentic paperback proportions (2:3), subtle spine crease,
 * real cover art loading via Coil, and heritage clothbound typographic fallback.
 */
@Composable
fun VellumBookCover(
    title: String,
    author: String,
    coverPath: String?,
    modifier: Modifier = Modifier,
    progress: Float? = null,
    cornerRadius: Dp = 5.dp,
    elevation: Dp = 4.dp,
    showSpineShadow: Boolean = true,
) {
    val colors = VellumTheme.colors
    val shape = RoundedCornerShape(cornerRadius)
    val validCover = remember(coverPath) {
        coverPath?.takeIf { it.isNotBlank() && File(it).exists() }
    }
    val swatch = remember(title, author) {
        val idx = abs((title + author).hashCode()) % ClothCoverPalettes.swatches.size
        ClothCoverPalettes.swatches[idx]
    }

    Box(
        modifier = modifier
            .aspectRatio(VellumSpacing.bookCoverAspectRatio)
            .shadow(
                elevation = if (colors.isDark) 0.dp else elevation,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.16f),
                spotColor = Color.Black.copy(alpha = 0.22f),
            )
            .clip(shape)
            .background(swatch.first)
            .border(
                width = 0.5.dp,
                color = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.09f),
                shape = shape,
            )
            .drawWithContent {
                drawContent()
                if (showSpineShadow) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Black.copy(alpha = 0.20f),
                            0.045f to Color.White.copy(alpha = 0.10f),
                            0.09f to Color.Black.copy(alpha = 0.06f),
                            0.14f to Color.Transparent,
                        ),
                    )
                }
            }
            .semantics { contentDescription = "Cover of $title by $author" },
    ) {
        if (validCover != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(File(validCover))
                    .crossfade(!VellumTheme.reducedMotion)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            // Heritage clothbound editorial cover fallback scaled cleanly to cover width
            androidx.compose.foundation.layout.BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
            ) {
                val w = maxWidth
                val isTiny = w < 70.dp
                val isCompact = w < 118.dp
                val outerPad = if (isTiny) 5.dp else if (isCompact) 6.dp else 11.dp
                val innerPadH = if (isTiny) 3.dp else if (isCompact) 5.dp else 10.dp
                val innerPadV = if (isTiny) 6.dp else if (isCompact) 8.dp else 14.dp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(outerPad)
                        .border(
                            width = 0.75.dp,
                            color = swatch.second.copy(alpha = 0.30f),
                            shape = RoundedCornerShape(2.dp),
                        )
                        .padding(horizontal = innerPadH, vertical = innerPadV),
                ) {
                    if (isTiny) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val monogram = title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "V"
                            Text(
                                text = monogram,
                                style = VellumTheme.typography.bookTitle.copy(
                                    fontFamily = LiterataFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 18.sp,
                                    lineHeight = 20.sp,
                                ),
                                color = swatch.second.copy(alpha = 0.92f),
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(3.dp))
                            Box(
                                modifier = Modifier
                                    .width(12.dp)
                                    .height(1.dp)
                                    .background(swatch.second.copy(alpha = 0.45f)),
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = author.uppercase(),
                                style = VellumTheme.typography.overline.copy(
                                    fontSize = if (isCompact) 6.5.sp else 8.5.sp,
                                    lineHeight = if (isCompact) 8.5.sp else 11.sp,
                                    letterSpacing = if (isCompact) 0.7.sp else 1.2.sp,
                                ),
                                color = swatch.second.copy(alpha = 0.78f),
                                textAlign = TextAlign.Center,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = title,
                                style = VellumTheme.typography.bookTitleCompact.copy(
                                    fontFamily = LiterataFontFamily,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = if (isCompact) 10.sp else 14.5.sp,
                                    lineHeight = if (isCompact) 13.sp else 19.sp,
                                ),
                                color = swatch.second,
                                textAlign = TextAlign.Center,
                                maxLines = 4,
                                softWrap = true,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Box(
                                modifier = Modifier
                                    .width(if (isCompact) 14.dp else 22.dp)
                                    .height(1.dp)
                                    .background(swatch.second.copy(alpha = 0.45f)),
                            )
                        }
                    }
                }
            }
        }

        if (progress != null && progress > 0.005f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.Black.copy(alpha = 0.30f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(colors.accent),
                )
            }
        }
    }
}

@Composable
fun VellumProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 3.dp,
    trackColor: Color = VellumTheme.colors.surfaceVariant,
    fillColor: Color = VellumTheme.colors.accent,
) {
    val reduced = VellumTheme.reducedMotion
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = if (reduced) 0 else 320),
        label = "vellumProgress",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(trackColor),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(fillColor),
        )
    }
}

@Composable
fun VellumPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
) {
    val colors = VellumTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = VellumSpacing.minTouchTarget),
        shape = RoundedCornerShape(10.dp),
        color = if (enabled) colors.primary else colors.surfaceVariant,
        contentColor = if (enabled) colors.onPrimary else colors.disabled,
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = VellumTheme.typography.button,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun VellumSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
) {
    val colors = VellumTheme.colors
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = VellumSpacing.minTouchTarget),
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        contentColor = if (enabled) colors.textPrimary else colors.disabled,
        border = BorderStroke(1.dp, if (enabled) colors.divider else colors.surfaceVariant),
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                style = VellumTheme.typography.button,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun VellumIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = VellumTheme.colors.textPrimary,
    enabled: Boolean = true,
    size: Dp = 22.dp,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(VellumSpacing.minTouchTarget),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else VellumTheme.colors.disabled,
            modifier = Modifier.size(size),
        )
    }
}

@Composable
fun VellumSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    onClear: (() -> Unit)? = { onQueryChange("") },
) {
    val colors = VellumTheme.colors
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceElevated,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(10.dp))
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = VellumTheme.typography.bodyCompact,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = VellumTheme.typography.bodyCompact.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch?.invoke() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty() && onClear != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun VellumFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
) {
    val colors = VellumTheme.colors
    val reduced = VellumTheme.reducedMotion
    val bg by animateColorAsState(
        targetValue = if (selected) colors.textPrimary else colors.surface,
        animationSpec = tween(if (reduced) 0 else 180),
        label = "chipBg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) colors.background else colors.textSecondary,
        animationSpec = tween(if (reduced) 0 else 180),
        label = "chipFg",
    )
    val borderCol = if (selected) colors.textPrimary else colors.divider

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 38.dp),
        shape = RoundedCornerShape(8.dp),
        color = bg,
        border = BorderStroke(1.dp, borderCol),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = VellumTheme.typography.metadata.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = fg,
                maxLines = 1,
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    style = VellumTheme.typography.metadata.copy(fontSize = 11.sp),
                    color = fg.copy(alpha = 0.72f),
                )
            }
        }
    }
}

@Composable
fun VellumSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    subtitle: String? = null,
) {
    val colors = VellumTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = VellumTheme.typography.sectionHeading,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = VellumTheme.typography.caption,
                    color = colors.textSecondary,
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Text(
                text = actionLabel,
                style = VellumTheme.typography.metadata.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.5.sp,
                ),
                color = colors.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(role = Role.Button, onClick = onActionClick)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun VellumSettingsRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
    trailingText: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = VellumTheme.colors
    val rowMod = modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 20.dp, vertical = 12.dp)

    Row(
        modifier = rowMod,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = VellumTheme.typography.body.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary,
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = VellumTheme.typography.caption,
                    color = colors.textSecondary,
                )
            }
        }
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = VellumTheme.typography.bodyCompact,
                color = colors.textSecondary,
                maxLines = 1,
            )
        }
        if (trailingContent != null) {
            trailingContent()
        }
    }
}

@Composable
fun VellumToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: ImageVector? = null,
) {
    val colors = VellumTheme.colors
    VellumSettingsRow(
        title = title,
        subtitle = subtitle,
        leadingIcon = leadingIcon,
        modifier = modifier,
        onClick = { onCheckedChange(!checked) },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = colors.onPrimary,
                    checkedTrackColor = colors.accent,
                    uncheckedThumbColor = colors.textSecondary,
                    uncheckedTrackColor = colors.surfaceVariant,
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        },
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun VellumSliderRow(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
) {
    val colors = VellumTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = VellumTheme.typography.bodyCompact.copy(fontWeight = FontWeight.Medium),
                color = colors.textPrimary,
            )
            Text(
                text = valueText,
                style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accent,
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
                inactiveTrackColor = colors.surfaceVariant,
            ),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .shadow(2.dp, CircleShape)
                        .clip(CircleShape)
                        .background(colors.accent)
                        .border(2.dp, colors.surface, CircleShape),
                )
            },
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    modifier = Modifier.height(4.dp),
                    colors = SliderDefaults.colors(
                        activeTrackColor = colors.accent,
                        inactiveTrackColor = colors.surfaceVariant,
                    ),
                    drawStopIndicator = null,
                    thumbTrackGapSize = 0.dp,
                )
            },
        )
    }
}

@Composable
fun VellumEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val colors = VellumTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 36.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(colors.surfaceElevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.textSecondary,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = VellumTheme.typography.bookTitle,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = VellumTheme.typography.bodyCompact.copy(fontStyle = FontStyle.Normal),
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(22.dp))
            VellumPrimaryButton(
                text = actionLabel,
                onClick = onAction,
            )
        }
    }
}

@Composable
fun VellumErrorState(
    title: String,
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    VellumEmptyState(
        icon = icon,
        title = title,
        message = message,
        actionLabel = retryLabel,
        onAction = onRetry,
        modifier = modifier,
    )
}

@Composable
fun VellumSkeletonBox(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 8.dp,
) {
    val colors = VellumTheme.colors
    val reduced = VellumTheme.reducedMotion
    if (reduced) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(colors.surfaceElevated),
        )
    } else {
        val transition = rememberInfiniteTransition(label = "shimmer")
        val progress by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "shimmerOffset",
        )
        val brush = Brush.linearGradient(
            colors = listOf(
                colors.surfaceElevated,
                colors.surfaceVariant,
                colors.surfaceElevated,
            ),
            start = Offset(progress * 600f - 200f, 0f),
            end = Offset(progress * 600f + 200f, 200f),
        )
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(cornerRadius))
                .background(brush),
        )
    }
}

data class VellumNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

@Composable
fun VellumBottomBar(
    items: List<VellumNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                val interactionSource = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = VellumSpacing.minTouchTarget)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        )
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(42.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) colors.accentContainer else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                            contentDescription = item.label,
                            tint = if (selected) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = item.label,
                        style = VellumTheme.typography.metadata.copy(
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (selected) colors.textPrimary else colors.textSecondary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun VellumDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = 0.75.dp,
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = thickness,
        color = VellumTheme.colors.divider,
    )
}

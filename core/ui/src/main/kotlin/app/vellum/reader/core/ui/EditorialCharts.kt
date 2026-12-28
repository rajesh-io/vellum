package app.vellum.reader.core.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.model.DailyReadingSummary
import app.vellum.reader.core.model.MonthlyBooksSummary

@Composable
fun EditorialBarChart(
    items: List<DailyReadingSummary>,
    goalMinutes: Int? = null,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    val maxVal = maxOf(
        items.maxOfOrNull { it.minutes } ?: 0,
        goalMinutes ?: 0,
        15,
    ).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .padding(horizontal = 4.dp),
        ) {
            if (items.isEmpty()) return@Canvas
            val count = items.size
            val gap = size.width * 0.045f
            val totalGap = gap * (count - 1).coerceAtLeast(1)
            val barWidth = ((size.width - totalGap) / count).coerceAtMost(32.dp.toPx())
            val actualRowWidth = barWidth * count + totalGap
            val startX = (size.width - actualRowWidth) / 2f

            // Baseline rule
            drawLine(
                color = colors.divider,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1.dp.toPx(),
            )

            // Goal dashed line
            if (goalMinutes != null && goalMinutes > 0) {
                val goalY = size.height * (1f - (goalMinutes / maxVal).coerceIn(0f, 1f))
                val dashWidth = 6.dp.toPx()
                val dashGap = 5.dp.toPx()
                var x = 0f
                while (x < size.width) {
                    drawLine(
                        color = colors.accent.copy(alpha = 0.45f),
                        start = Offset(x, goalY),
                        end = Offset((x + dashWidth).coerceAtMost(size.width), goalY),
                        strokeWidth = 1.dp.toPx(),
                    )
                    x += dashWidth + dashGap
                }
            }

            items.forEachIndexed { idx, item ->
                val x = startX + idx * (barWidth + gap)
                val fraction = (item.minutes / maxVal).coerceIn(0f, 1f)
                val barHeight = (size.height * fraction).coerceAtLeast(if (item.minutes > 0) 6.dp.toPx() else 2.dp.toPx())
                val topY = size.height - barHeight
                val isGoalMet = goalMinutes != null && item.minutes >= goalMinutes
                val fill = when {
                    item.minutes == 0 -> colors.surfaceVariant
                    isGoalMet -> colors.accent
                    else -> colors.accent.copy(alpha = 0.58f)
                }
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            items.forEach { item ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = item.label,
                        style = VellumTheme.typography.metadata.copy(fontSize = 11.sp),
                        color = colors.textSecondary,
                    )
                    if (item.minutes > 0) {
                        Text(
                            text = "${item.minutes}m",
                            style = VellumTheme.typography.caption.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = colors.textTertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyTrendChart(
    items: List<MonthlyBooksSummary>,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    val maxVal = maxOf(items.maxOfOrNull { it.totalMinutes } ?: 0, 30).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .padding(horizontal = 8.dp, vertical = 8.dp),
        ) {
            if (items.size < 2) return@Canvas
            val stepX = size.width / (items.size - 1)
            val points = items.mapIndexed { idx, item ->
                val x = idx * stepX
                val y = size.height * (1f - (item.totalMinutes / maxVal).coerceIn(0f, 1f))
                Offset(x, y)
            }

            // Subtle baseline
            drawLine(
                color = colors.divider,
                start = Offset(0f, size.height),
                end = Offset(size.width, size.height),
                strokeWidth = 1.dp.toPx(),
            )

            // Area under line
            val areaPath = Path().apply {
                moveTo(points.first().x, size.height)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, size.height)
                close()
            }
            drawPath(areaPath, color = colors.accent.copy(alpha = 0.11f))

            // Line stroke
            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(
                path = linePath,
                color = colors.accent,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            // Points
            points.forEach { p ->
                drawCircle(color = colors.surface, radius = 4.5.dp.toPx(), center = p)
                drawCircle(color = colors.accent, radius = 3.dp.toPx(), center = p)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            items.forEach { item ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = item.monthLabel,
                        style = VellumTheme.typography.metadata.copy(fontSize = 11.sp),
                        color = colors.textSecondary,
                    )
                    Text(
                        text = "${item.booksCompleted} bk",
                        style = VellumTheme.typography.caption.copy(fontSize = 10.sp),
                        color = colors.textTertiary,
                    )
                }
            }
        }
    }
}

@Composable
fun GoalProgressRing(
    progress: Float,
    centerLabel: String,
    centerSublabel: String,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    androidx.compose.foundation.layout.Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
            val pad = stroke.width / 2f
            val arcSize = Size(size.width - stroke.width, size.height - stroke.width)
            drawArc(
                color = colors.surfaceVariant,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = stroke,
            )
            drawArc(
                color = colors.accent,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = stroke,
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = VellumTheme.typography.bookTitle.copy(fontSize = 18.sp),
                color = colors.textPrimary,
            )
            Text(
                text = centerSublabel,
                style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp),
                color = colors.textSecondary,
            )
        }
    }
}

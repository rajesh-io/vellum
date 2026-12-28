package app.vellum.reader.feature.statistics

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.vellum.reader.core.common.FormatUtils
import app.vellum.reader.core.designsystem.VellumDivider
import app.vellum.reader.core.designsystem.VellumEmptyState
import app.vellum.reader.core.designsystem.VellumIconButton
import app.vellum.reader.core.designsystem.VellumPrimaryButton
import app.vellum.reader.core.designsystem.VellumProgressBar
import app.vellum.reader.core.designsystem.VellumSectionHeader
import app.vellum.reader.core.designsystem.VellumSpacing
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.model.ReadingGoals
import app.vellum.reader.core.ui.EditorialBarChart
import app.vellum.reader.core.ui.GoalProgressRing
import app.vellum.reader.core.ui.MonthlyTrendChart
import kotlin.math.roundToInt

@Composable
fun StatisticsRoute(
    viewModel: StatisticsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showGoalsDialog by remember { mutableStateOf(false) }

    StatisticsScreenContent(
        state = state,
        onEditGoals = { showGoalsDialog = true },
        onDeleteVocabulary = viewModel::deleteVocabulary,
    )

    if (showGoalsDialog) {
        GoalsEditorDialog(
            goals = state.stats.goals,
            onDismiss = { showGoalsDialog = false },
            onSave = { updated ->
                viewModel.saveGoals(updated)
                showGoalsDialog = false
            },
        )
    }
}

@Composable
fun StatisticsScreenContent(
    state: StatisticsUiState,
    onEditGoals: () -> Unit,
    onDeleteVocabulary: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = VellumTheme.colors
    val stats = state.stats
    val todayMin = (stats.todayReadingSeconds / 60L).toInt()
    val dailyFraction = if (stats.goals.dailyMinutesGoal > 0) {
        todayMin.toFloat() / stats.goals.dailyMinutesGoal.toFloat()
    } else 0f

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
                text = "Statistics",
                style = VellumTheme.typography.displayHeading.copy(fontSize = 27.sp),
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            VellumIconButton(
                icon = Icons.Outlined.Edit,
                contentDescription = "Edit reading goals",
                onClick = onEditGoals,
            )
        }

        if (stats.totalBooks == 0 && stats.recentSessions.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                VellumEmptyState(
                    icon = Icons.Outlined.AutoGraph,
                    title = "Your reading journal is blank",
                    message = "Import a book and spend a few minutes reading to see streaks, trends, and reading goals here. All stats stay strictly on your device.",
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = VellumSpacing.screenHorizontal, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Daily Goal + Streak Hero
                item(key = "hero") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                        ) {
                            GoalProgressRing(
                                progress = dailyFraction,
                                centerLabel = "${todayMin}m",
                                centerSublabel = "of ${stats.goals.dailyMinutesGoal}m",
                                modifier = Modifier.size(96.dp),
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "TODAY'S GOAL",
                                    style = VellumTheme.typography.overline,
                                    color = colors.accent,
                                )
                                Text(
                                    text = if (todayMin >= stats.goals.dailyMinutesGoal) "Daily target reached" else "${stats.goals.dailyMinutesGoal - todayMin} minutes left today",
                                    style = VellumTheme.typography.bookTitle.copy(fontSize = 17.sp),
                                    color = colors.textPrimary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    MiniStat("Streak", "${stats.currentStreakDays}d")
                                    MiniStat("Best", "${stats.longestStreakDays}d")
                                    MiniStat("Avg", "${stats.averageSessionMinutes}m")
                                }
                            }
                        }
                    }
                }

                // KPI Summary Row
                item(key = "kpis") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        KpiTile("Total Time", FormatUtils.formatReadingTime(stats.totalReadingSeconds), Modifier.weight(1f))
                        KpiTile("Completed", "${stats.booksCompleted}", Modifier.weight(1f))
                        KpiTile("Reading", "${stats.booksCurrentlyReading}", Modifier.weight(1f))
                        KpiTile("Library", "${stats.totalBooks}", Modifier.weight(1f))
                    }
                }

                // Yearly & Weekly Goal Progress
                item(key = "goals_card") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            VellumSectionHeader("Goals", actionLabel = "Edit", onActionClick = onEditGoals)
                            val weekMin = (stats.thisWeekReadingSeconds / 60L).toInt()
                            GoalBarRow("Weekly time", "${FormatUtils.formatMinutes(weekMin)} / ${FormatUtils.formatMinutes(stats.goals.weeklyMinutesGoal)}", weekMin.toFloat() / stats.goals.weeklyMinutesGoal.coerceAtLeast(1))
                            GoalBarRow("Books this year", "${stats.booksCompletedThisYear} / ${stats.goals.yearlyBooksGoal} books", stats.booksCompletedThisYear.toFloat() / stats.goals.yearlyBooksGoal.coerceAtLeast(1))
                            stats.estimatedCompletionMinutesRemaining?.let { est ->
                                Text(
                                    text = "Estimated ${FormatUtils.formatMinutes(est)} remaining across currently reading titles (estimate, not fixed page counts).",
                                    style = VellumTheme.typography.caption.copy(fontSize = 11.sp),
                                    color = colors.textTertiary,
                                )
                            }
                        }
                    }
                }

                // Last 7 Days Chart
                item(key = "weekly_chart") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            VellumSectionHeader("Last 7 Days", subtitle = "Dashed line shows your daily goal")
                            EditorialBarChart(items = stats.last7Days, goalMinutes = stats.goals.dailyMinutesGoal)
                        }
                    }
                }

                // Monthly Trend Chart
                item(key = "monthly_chart") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            VellumSectionHeader("6-Month Reading Trend", subtitle = "Minutes read & books completed")
                            MonthlyTrendChart(items = stats.last6Months)
                        }
                    }
                }

                // Time Distribution by Book
                if (stats.bookTimeDistribution.isNotEmpty()) {
                    item(key = "distribution") {
                        val maxMin = stats.bookTimeDistribution.maxOf { it.second }.coerceAtLeast(1)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                VellumSectionHeader("Time by Book")
                                stats.bookTimeDistribution.forEach { (title, minutes) ->
                                    GoalBarRow(title, FormatUtils.formatMinutes(minutes), minutes.toFloat() / maxMin)
                                }
                            }
                        }
                    }
                }

                // Recent Reading History
                if (stats.recentSessions.isNotEmpty()) {
                    item(key = "history_header") {
                        VellumSectionHeader("Recent Sessions")
                    }
                    items(stats.recentSessions.take(6), key = { it.id }) { session ->
                        val bookTitle = state.booksById[session.bookId]?.title ?: "Book"
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(bookTitle, style = VellumTheme.typography.bodyCompact.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(FormatUtils.formatRelativeTime(session.endedAtEpochMs), style = VellumTheme.typography.caption, color = colors.textSecondary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(FormatUtils.formatReadingTime(session.durationSeconds), style = VellumTheme.typography.metadata.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
                        }
                        VellumDivider(thickness = 0.5.dp)
                    }
                }

                // Vocabulary Notebook
                if (state.vocabulary.isNotEmpty()) {
                    item(key = "vocab_header") {
                        Spacer(Modifier.height(4.dp))
                        VellumSectionHeader("Saved Vocabulary (${state.vocabulary.size})")
                    }
                    items(state.vocabulary.take(10), key = { "voc_${it.id}" }) { v ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(v.word.replaceFirstChar { it.uppercase() }, style = VellumTheme.typography.bodyCompact.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
                                    v.pronunciation?.let { Text(it, style = VellumTheme.typography.caption.copy(fontStyle = FontStyle.Italic), color = colors.textTertiary) }
                                }
                                Text(v.definition, style = VellumTheme.typography.caption, color = colors.textSecondary)
                            }
                            VellumIconButton(Icons.Outlined.DeleteOutline, "Remove word", { onDeleteVocabulary(v.id) }, size = 18.dp)
                        }
                        VellumDivider(thickness = 0.5.dp)
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun KpiTile(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = VellumTheme.colors
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = colors.surface,
        modifier = modifier,
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = VellumTheme.typography.bookTitle.copy(fontSize = 17.sp), color = colors.textPrimary, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(label, style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp), color = colors.textSecondary, maxLines = 1)
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    val colors = VellumTheme.colors
    Column {
        Text(value, style = VellumTheme.typography.bodyCompact.copy(fontWeight = FontWeight.SemiBold), color = colors.textPrimary)
        Text(label, style = VellumTheme.typography.caption.copy(fontSize = 10.5.sp), color = colors.textSecondary)
    }
}

@Composable
private fun GoalBarRow(label: String, valueText: String, progress: Float) {
    val colors = VellumTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = VellumTheme.typography.caption.copy(fontWeight = FontWeight.Medium), color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(valueText, style = VellumTheme.typography.caption, color = colors.textSecondary)
        }
        VellumProgressBar(progress = progress, height = 4.dp)
    }
}

@Composable
private fun GoalsEditorDialog(
    goals: ReadingGoals,
    onDismiss: () -> Unit,
    onSave: (ReadingGoals) -> Unit,
) {
    val colors = VellumTheme.colors
    var daily by remember { mutableFloatStateOf(goals.dailyMinutesGoal.toFloat()) }
    var weekly by remember { mutableFloatStateOf(goals.weeklyMinutesGoal.toFloat()) }
    var yearly by remember { mutableFloatStateOf(goals.yearlyBooksGoal.toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text("Reading Goals", style = VellumTheme.typography.bookTitle, color = colors.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Daily reading: ${daily.roundToInt()} min", style = VellumTheme.typography.bodyCompact, color = colors.textPrimary)
                Slider(value = daily, onValueChange = { daily = it }, valueRange = 10f..180f)
                Text("Weekly reading: ${weekly.roundToInt()} min", style = VellumTheme.typography.bodyCompact, color = colors.textPrimary)
                Slider(value = weekly, onValueChange = { weekly = it }, valueRange = 60f..1200f)
                Text("Yearly books: ${yearly.roundToInt()} books", style = VellumTheme.typography.bodyCompact, color = colors.textPrimary)
                Slider(value = yearly, onValueChange = { yearly = it }, valueRange = 1f..100f)
            }
        },
        confirmButton = {
            VellumPrimaryButton("Save Goals", onClick = {
                onSave(
                    goals.copy(
                        dailyMinutesGoal = daily.roundToInt(),
                        weeklyMinutesGoal = weekly.roundToInt(),
                        yearlyBooksGoal = yearly.roundToInt(),
                    ),
                )
            })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = colors.textSecondary) } },
    )
}

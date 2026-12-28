package app.vellum.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.vellum.reader.core.designsystem.VellumBottomBar
import app.vellum.reader.core.designsystem.VellumNavItem
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.model.AccentPalette
import app.vellum.reader.core.model.AppSettings
import app.vellum.reader.core.model.AppThemeMode
import app.vellum.reader.core.model.Book
import app.vellum.reader.core.model.BookCollection
import app.vellum.reader.core.model.DailyReadingSummary
import app.vellum.reader.core.model.LibraryViewMode
import app.vellum.reader.core.model.MonthlyBooksSummary
import app.vellum.reader.core.model.ReaderFontFamily
import app.vellum.reader.core.model.ReaderPreferences
import app.vellum.reader.core.model.ReaderThemePreset
import app.vellum.reader.core.model.ReadingGoals
import app.vellum.reader.core.model.ReadingSession
import app.vellum.reader.core.model.ReadingStatistics
import app.vellum.reader.core.model.ReadingStatus
import app.vellum.reader.core.model.SmartShelf
import app.vellum.reader.core.model.VocabularyEntry
import app.vellum.reader.feature.collections.CollectionsScreenContent
import app.vellum.reader.feature.collections.CollectionsUiState
import app.vellum.reader.feature.collections.SmartShelfSummary
import app.vellum.reader.feature.library.LibraryScreenContent
import app.vellum.reader.feature.library.LibraryUiState
import app.vellum.reader.feature.reader.PendingSelection
import app.vellum.reader.feature.reader.ReaderBottomControlsBar
import app.vellum.reader.feature.reader.ReaderTopControlsBar
import app.vellum.reader.feature.reader.ReadingSettingsContent
import app.vellum.reader.feature.reader.TextSelectionActionBar
import app.vellum.reader.feature.reader.TtsMiniPlayerBar
import app.vellum.reader.feature.settings.SettingsScreenContent
import app.vellum.reader.feature.settings.SettingsUiState
import app.vellum.reader.feature.statistics.StatisticsScreenContent
import app.vellum.reader.feature.statistics.StatisticsUiState
import app.vellum.reader.feature.tts.TtsPlaybackState
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class VellumScreenshotQaTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val now = 1_798_486_000_000L

    private val fixtureBooks = listOf(
        Book(
            id = "1", title = "Invisible Cities", authors = listOf("Italo Calvino"),
            series = "Italian Classics", filePath = "", fileName = "invisible.epub", fileSizeBytes = 640_000, fileHash = "h1",
            readingStatus = ReadingStatus.CURRENTLY_READING, isFavorite = true, progress = 0.64f,
            currentChapterTitle = "Cities & Memory · V", totalReadingTimeSeconds = 11_400, dateAddedEpochMs = now - 86400_000L * 4, lastOpenedEpochMs = now - 1800_000L,
        ),
        Book(
            id = "2", title = "The Left Hand of Darkness", authors = listOf("Ursula K. Le Guin"),
            series = "Hainish Cycle", seriesIndex = 4.0, filePath = "", fileName = "lefthand.epub", fileSizeBytes = 1_120_000, fileHash = "h2",
            readingStatus = ReadingStatus.CURRENTLY_READING, isFavorite = true, progress = 0.28f,
            currentChapterTitle = "The Place Inside the Blizzard", totalReadingTimeSeconds = 6_300, dateAddedEpochMs = now - 86400_000L * 3, lastOpenedEpochMs = now - 86400_000L,
        ),
        Book(
            id = "3", title = "The Poetics of Space", authors = listOf("Gaston Bachelard"),
            filePath = "", fileName = "poetics.epub", fileSizeBytes = 890_000, fileHash = "h3",
            readingStatus = ReadingStatus.WANT_TO_READ, progress = 0f, dateAddedEpochMs = now - 86400_000L * 2,
        ),
        Book(
            id = "4", title = "In Praise of Shadows", authors = listOf("Jun'ichirō Tanizaki"),
            filePath = "", fileName = "shadows.epub", fileSizeBytes = 410_000, fileHash = "h4",
            readingStatus = ReadingStatus.FINISHED, isFavorite = true, progress = 1.0f, totalReadingTimeSeconds = 4_800, dateAddedEpochMs = now - 86400_000L * 10,
        ),
        Book(
            id = "5", title = "Meditations", authors = listOf("Marcus Aurelius"),
            filePath = "", fileName = "meditations.epub", fileSizeBytes = 520_000, fileHash = "h5",
            readingStatus = ReadingStatus.CURRENTLY_READING, progress = 0.45f, dateAddedEpochMs = now - 86400_000L * 6,
        ),
        Book(
            id = "6", title = "Ficciones", authors = listOf("Jorge Luis Borges"),
            filePath = "", fileName = "ficciones.epub", fileSizeBytes = 470_000, fileHash = "h6",
            readingStatus = ReadingStatus.WANT_TO_READ, progress = 0f, dateAddedEpochMs = now - 86400_000L,
        ),
    )

    private val navItems = listOf(
        VellumNavItem("Library", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
        VellumNavItem("Collections", Icons.Filled.CollectionsBookmark, Icons.Outlined.CollectionsBookmark),
        VellumNavItem("Statistics", Icons.Filled.AutoGraph, Icons.Outlined.AutoGraph),
        VellumNavItem("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
    )

    private fun libraryState(mode: LibraryViewMode = LibraryViewMode.COMFORTABLE_GRID) = LibraryUiState(
        isLoading = false,
        allBooks = fixtureBooks,
        filteredBooks = fixtureBooks,
        continueReadingBook = fixtureBooks.first(),
        recentlyAddedBooks = fixtureBooks.take(5),
        viewMode = mode,
    )

    @Test
    fun qa_01_library_warm_paper() {
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.WARM_PAPER, accentPalette = AccentPalette.TERRACOTTA) {
                Column(Modifier.fillMaxSize()) {
                    LibraryScreenContent(
                        state = libraryState(),
                        onOpenBook = {}, onOpenSettings = {}, onImportClick = {}, onImportFolderClick = {},
                        onSearchToggle = {}, onSearchQueryChange = {}, onSelectShelf = {}, onSetSort = {},
                        onSetViewMode = {}, onMoreClick = {}, onDismissImportProgress = {},
                        modifier = Modifier.weight(1f),
                    )
                    VellumBottomBar(navItems, 0, {})
                }
            }
        }
        composeRule.onNodeWithText("Vellum").assertIsDisplayed()
        composeRule.onNodeWithText("CONTINUE READING").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/01_library_warm_paper.png")
    }

    @Test
    fun qa_02_library_dark() {
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.DARK, accentPalette = AccentPalette.TERRACOTTA) {
                Column(Modifier.fillMaxSize()) {
                    LibraryScreenContent(
                        state = libraryState(),
                        onOpenBook = {}, onOpenSettings = {}, onImportClick = {}, onImportFolderClick = {},
                        onSearchToggle = {}, onSearchQueryChange = {}, onSelectShelf = {}, onSetSort = {},
                        onSetViewMode = {}, onMoreClick = {}, onDismissImportProgress = {},
                        modifier = Modifier.weight(1f),
                    )
                    VellumBottomBar(navItems, 0, {})
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/02_library_dark.png")
    }

    @Test
    fun qa_03_library_amoled_list() {
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.AMOLED, accentPalette = AccentPalette.FOREST) {
                Column(Modifier.fillMaxSize()) {
                    LibraryScreenContent(
                        state = libraryState(LibraryViewMode.LIST),
                        onOpenBook = {}, onOpenSettings = {}, onImportClick = {}, onImportFolderClick = {},
                        onSearchToggle = {}, onSearchQueryChange = {}, onSelectShelf = {}, onSetSort = {},
                        onSetViewMode = {}, onMoreClick = {}, onDismissImportProgress = {},
                        modifier = Modifier.weight(1f),
                    )
                    VellumBottomBar(navItems, 0, {})
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/03_library_amoled_list.png")
    }

    @Test
    fun qa_04_library_empty() {
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.WARM_PAPER) {
                Column(Modifier.fillMaxSize()) {
                    LibraryScreenContent(
                        state = LibraryUiState(isLoading = false),
                        onOpenBook = {}, onOpenSettings = {}, onImportClick = {}, onImportFolderClick = {},
                        onSearchToggle = {}, onSearchQueryChange = {}, onSelectShelf = {}, onSetSort = {},
                        onSetViewMode = {}, onMoreClick = {}, onDismissImportProgress = {},
                        modifier = Modifier.weight(1f),
                    )
                    VellumBottomBar(navItems, 0, {})
                }
            }
        }
        composeRule.onNodeWithText("Your bookshelf awaits").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/04_library_empty.png")
    }

    @Test
    fun qa_05_collections_warm_paper() {
        val state = CollectionsUiState(
            smartShelves = listOf(
                SmartShelfSummary(SmartShelf.CURRENTLY_READING, "Reading", 3, emptyList()),
                SmartShelfSummary(SmartShelf.WANT_TO_READ, "Want to Read", 2, emptyList()),
                SmartShelfSummary(SmartShelf.FINISHED, "Finished", 1, emptyList()),
                SmartShelfSummary(SmartShelf.FAVORITES, "Favorites", 3, emptyList()),
                SmartShelfSummary(SmartShelf.RECENTLY_ADDED, "Recent Adds", 6, emptyList()),
                SmartShelfSummary(SmartShelf.RECENTLY_OPENED, "Last Opened", 4, emptyList()),
            ),
            collections = listOf(
                BookCollection("c1", "Architecture & Space", "Essays on rooms, light, and cities", now, now, 3),
                BookCollection("c2", "Nightstand Fiction", "Quiet stories for late evenings", now, now, 2),
                BookCollection("c3", "Philosophy", "Stoicism, phenomenology, ethics", now, now, 4),
            ),
        )
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.WARM_PAPER) {
                Column(Modifier.fillMaxSize()) {
                    CollectionsScreenContent(state, {}, {}, {}, Modifier.weight(1f))
                    VellumBottomBar(navItems, 1, {})
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/05_collections_warm_paper.png")
    }

    @Test
    fun qa_06_statistics_warm_paper() {
        val state = StatisticsUiState(
            stats = ReadingStatistics(
                totalBooks = 14, booksCompleted = 5, booksCurrentlyReading = 3, booksWantToRead = 6,
                totalReadingSeconds = 42 * 3600L, todayReadingSeconds = 24 * 60L, thisWeekReadingSeconds = 195 * 60L,
                booksCompletedThisYear = 5, currentStreakDays = 9, longestStreakDays = 21, averageSessionMinutes = 32,
                estimatedCompletionMinutesRemaining = 260,
                last7Days = listOf(
                    DailyReadingSummary(1, "M", 25), DailyReadingSummary(2, "T", 40),
                    DailyReadingSummary(3, "W", 18), DailyReadingSummary(4, "T", 34),
                    DailyReadingSummary(5, "F", 52), DailyReadingSummary(6, "S", 48),
                    DailyReadingSummary(7, "S", 24),
                ),
                last6Months = listOf(
                    MonthlyBooksSummary("Jul", 1, 210), MonthlyBooksSummary("Aug", 0, 140),
                    MonthlyBooksSummary("Sep", 1, 320), MonthlyBooksSummary("Oct", 2, 410),
                    MonthlyBooksSummary("Nov", 0, 280), MonthlyBooksSummary("Dec", 1, 390),
                ),
                bookTimeDistribution = listOf("Invisible Cities" to 190, "Left Hand of Darkness" to 105, "Shadows" to 80),
                recentSessions = listOf(ReadingSession("s1", "1", now - 3600_000L, now - 1200_000L, 2400L, 0.58f, 0.64f, 20000L)),
                goals = ReadingGoals(30, 5, 240, 24),
            ),
            vocabulary = listOf(VocabularyEntry("v1", "palimpsest", "A manuscript reused after earlier writing was erased.", "/ˈpæl.ɪmp.sest/", createdAtEpochMs = now)),
            booksById = fixtureBooks.associateBy { it.id },
        )
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.WARM_PAPER) {
                Column(Modifier.fillMaxSize()) {
                    StatisticsScreenContent(state, {}, {}, Modifier.weight(1f))
                    VellumBottomBar(navItems, 2, {})
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/06_statistics_warm_paper.png")
    }

    @Test
    fun qa_07_settings_dark() {
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.DARK, accentPalette = AccentPalette.TERRACOTTA) {
                Column(Modifier.fillMaxSize()) {
                    SettingsScreenContent(
                        state = SettingsUiState(settings = AppSettings(themeMode = AppThemeMode.DARK, lastBackupEpochMs = now - 7200_000L)),
                        onSetThemeMode = {}, onSetAccent = {}, onSetDynamicColor = {}, onSetReducedMotion = {},
                        onSetHaptics = {}, onSetOnlineDict = {}, onSetOnlineTranslate = {}, onSetReminder = {},
                        onSetDefaultReaderTheme = {}, onExportBackup = {}, onRestoreBackup = {},
                        modifier = Modifier.weight(1f),
                    )
                    VellumBottomBar(navItems, 3, {})
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/07_settings_dark.png")
    }

    @Test
    fun qa_08_reader_appearance_sepia() {
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.SEPIA) {
                Surface(color = VellumTheme.colors.surface, modifier = Modifier.fillMaxSize()) {
                    Box(contentAlignment = Alignment.BottomCenter) {
                        ReadingSettingsContent(
                            preferences = ReaderPreferences(
                                themePreset = ReaderThemePreset.SEPIA,
                                fontFamily = ReaderFontFamily.LITERATA,
                                fontSizeMultiplier = 1.1f,
                            ),
                            applyToBookOnly = true,
                            customFonts = emptyList(),
                            onToggleApplyToBook = {},
                            onUpdatePreferences = {},
                            onImportCustomFont = {},
                            onResetToDefault = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/08_reader_appearance_sepia.png")
    }

    @Test
    fun qa_09_reader_immersive_overlays() {
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.WARM_PAPER) {
                Box(Modifier.fillMaxSize().background(Color(0xFFFAF7F2))) {
                    androidx.compose.material3.Text(
                        text = "Arriving at each new city, the traveler finds again a past of his that he did not know he had: the foreignness of what you no longer are or no longer possess lies in wait for you in foreign, unpossessed places.\n\nMemory's images, once they are fixed in words, are erased. Perhaps I am afraid of losing Venice all at once, if I speak of it.",
                        color = Color(0xFF24201B),
                        style = VellumTheme.typography.readingContent.copy(fontSize = 18.sp, lineHeight = 30.sp),
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 32.dp),
                    )
                    ReaderTopControlsBar(
                        visible = true,
                        title = "Invisible Cities",
                        chapterTitle = "Cities & Memory · V",
                        isBookmarked = true,
                        onBack = {}, onToggleBookmark = {}, onOpenTts = {}, onOpenSearch = {}, onOpenToc = {},
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                        TextSelectionActionBar(
                            selection = PendingSelection("Memory's images, once they are fixed in words, are erased.", "{}", "Cities & Memory", 4, 0.64f),
                            onHighlight = {}, onAddNote = {}, onDefine = {}, onCopy = {}, onShare = {},
                            onTranslate = {}, onWikipedia = {}, onDismiss = {},
                        )
                        TtsMiniPlayerBar(
                            ttsState = TtsPlaybackState(isPlaying = true, chapterTitle = "Cities & Memory · V", paragraphs = listOf("Arriving at each new city…"), speed = 1.1f),
                            onTogglePlayPause = {}, onOpenFullPlayer = {}, onStop = {},
                        )
                        ReaderBottomControlsBar(
                            visible = true,
                            progress = 0.64f,
                            currentChapterTitle = "Cities & Memory · V",
                            currentPosition = 84,
                            totalPositions = 132,
                            onSeekProgression = {}, onPrevChapter = {}, onNextChapter = {},
                            onOpenToc = {}, onOpenAnnotations = {}, onOpenSettings = {},
                        )
                    }
                }
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/09_reader_immersive_overlays.png")
    }

    @Test
    @Config(sdk = [34], qualifiers = "w840dp-h1080dp-xhdpi")
    fun qa_10_library_tablet() {
        composeRule.setContent {
            VellumTheme(themeMode = AppThemeMode.WARM_PAPER) {
                LibraryScreenContent(
                    state = libraryState(),
                    onOpenBook = {}, onOpenSettings = {}, onImportClick = {}, onImportFolderClick = {},
                    onSearchToggle = {}, onSearchQueryChange = {}, onSelectShelf = {}, onSetSort = {},
                    onSetViewMode = {}, onMoreClick = {}, onDismissImportProgress = {},
                )
            }
        }
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/10_library_tablet.png")
    }
}

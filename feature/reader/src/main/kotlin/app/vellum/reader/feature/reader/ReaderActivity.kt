package app.vellum.reader.feature.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.os.IBinder
import android.view.ActionMode
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.vellum.reader.core.common.ZipSafety
import app.vellum.reader.core.datastore.VellumPreferencesDataSource
import app.vellum.reader.core.designsystem.VellumErrorState
import app.vellum.reader.core.designsystem.VellumPrimaryButton
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.epub.ReadiumPublicationHandle
import app.vellum.reader.core.epub.ReadiumStyleMapper
import app.vellum.reader.core.model.Highlight
import app.vellum.reader.core.model.HighlightColor
import app.vellum.reader.core.model.OrientationLock
import app.vellum.reader.core.model.ReaderPreferences
import app.vellum.reader.feature.tts.TtsPlaybackState
import app.vellum.reader.feature.tts.VellumTtsService
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.services.locateProgression
import org.readium.r2.shared.util.AbsoluteUrl
import java.net.URLEncoder
import javax.inject.Inject

@OptIn(org.readium.r2.shared.ExperimentalReadiumApi::class)
@AndroidEntryPoint
class ReaderActivity : AppCompatActivity(), EpubNavigatorFragment.Listener {

    private val viewModel: ReaderViewModel by viewModels()

    @Inject lateinit var styleMapper: ReadiumStyleMapper
    @Inject lateinit var preferencesDataSource: VellumPreferencesDataSource

    private var navigatorFragment: EpubNavigatorFragment? = null
    private var fragmentContainerId: Int = View.generateViewId()
    private var navigatorAttached = false

    private var ttsService: VellumTtsService? = null
    private var ttsBound = false
    private val ttsStateFlow = MutableStateFlow(TtsPlaybackState())

    private val ttsConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? VellumTtsService.LocalBinder ?: return
            val svc = binder.getService()
            ttsService = svc
            ttsBound = true
            lifecycleScope.launch {
                svc.state.collect { ttsStateFlow.value = it }
            }
            svc.onChapterFinished = { _, chapterIndex ->
                lifecycleScope.launch {
                    val nextIdx = chapterIndex + 1
                    val handle = viewModel.getPublicationHandle()
                    if (handle != null && nextIdx < handle.chapterCount) {
                        val nextParagraphs = viewModel.loadChapterParagraphs(nextIdx)
                        val book = viewModel.uiState.value.book
                        if (nextParagraphs.isNotEmpty() && book != null) {
                            svc.startReading(
                                bookId = book.id,
                                bookTitle = book.title,
                                chapterTitle = handle.chapterTitleForIndex(nextIdx) ?: "Chapter ${nextIdx + 1}",
                                chapterIndex = nextIdx,
                                paragraphs = nextParagraphs,
                                speed = viewModel.uiState.value.preferences.ttsSpeed,
                                voiceName = viewModel.uiState.value.preferences.ttsVoiceName,
                            )
                        }
                    }
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            ttsService = null
            ttsBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Install safe fallback FragmentFactory before super.onCreate so process-death
        // restoration never crashes if Readium's EpubNavigatorFragment is recreated early.
        supportFragmentManager.fragmentFactory = SafeFallbackFragmentFactory()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val bookId = intent.getStringExtra(EXTRA_BOOK_ID)
        if (bookId.isNullOrBlank()) {
            finish()
            return
        }

        // Bind TTS service softly for instant Read Aloud support
        runCatching {
            val ttsIntent = Intent(this, VellumTtsService::class.java)
            bindService(ttsIntent, ttsConnection, Context.BIND_AUTO_CREATE)
        }

        viewModel.loadBook(bookId) { handle, book ->
            val readiumHandle = handle as? ReadiumPublicationHandle ?: return@loadBook
            attachReadiumNavigator(readiumHandle, book.currentLocatorJson)
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        applyWindowPreferences(state.preferences)
                        navigatorFragment?.let { nav ->
                            val customFontName = state.customFonts.find { it.id == state.preferences.customFontId }?.name
                            val enginePrefs = styleMapper.toEnginePreferences(state.preferences, customFontName)
                            runCatching { nav.submitPreferences(enginePrefs) }
                            applyHighlightDecorations(nav, state.highlights)
                        }
                    }
                }
            }
        }

        setContent {
            val appSettings by preferencesDataSource.appSettings.collectAsStateWithLifecycle(
                app.vellum.reader.core.model.AppSettings(),
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val ttsState by ttsStateFlow.collectAsStateWithLifecycle()
            val snackbarHostState = remember { SnackbarHostState() }
            var showNoteEditorForSelection by remember { mutableStateOf(false) }

            LaunchedEffect(uiState.message) {
                uiState.message?.let { msg ->
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearMessage()
                }
            }

            VellumTheme(
                themeMode = appSettings.themeMode,
                accentPalette = appSettings.accentPalette,
                useDynamicColor = appSettings.useDynamicColor,
                reducedMotion = appSettings.reducedMotion,
            ) {
                ReaderScreenRoot(
                    uiState = uiState,
                    ttsState = ttsState,
                    containerId = fragmentContainerId,
                    snackbarHostState = snackbarHostState,
                    onBack = {
                        viewModel.flushReadingSession()
                        finish()
                    },
                    onRetry = {
                        viewModel.loadBook(bookId) { handle, book ->
                            val readiumHandle = handle as? ReadiumPublicationHandle ?: return@loadBook
                            attachReadiumNavigator(readiumHandle, book.currentLocatorJson)
                        }
                    },
                    onToggleBookmark = viewModel::toggleBookmarkAtCurrentLocation,
                    onOpenSheet = viewModel::openSheet,
                    onCloseSheet = viewModel::closeSheet,
                    onSeekProgression = { progression ->
                        val handle = viewModel.getPublicationHandle() as? ReadiumPublicationHandle
                        if (handle != null) {
                            lifecycleScope.launch {
                                val loc = handle.publication.locateProgression(progression.toDouble())
                                if (loc != null) navigatorFragment?.go(loc, animated = false)
                            }
                        }
                    },
                    onPrevChapter = { jumpRelativeChapter(-1) },
                    onNextChapter = { jumpRelativeChapter(1) },
                    onSelectToc = { item ->
                        viewModel.closeSheet()
                        val handle = viewModel.getPublicationHandle() as? ReadiumPublicationHandle
                        val link = handle?.publication?.readingOrder?.getOrNull(item.chapterIndex)
                        if (link != null) {
                            navigatorFragment?.go(link, animated = true)
                        }
                    },
                    onJumpToLocatorJson = { locJson ->
                        viewModel.closeSheet()
                        parseLocator(locJson)?.let { navigatorFragment?.go(it, animated = true) }
                    },
                    onUpdateSearchQuery = viewModel::updateSearchQuery,
                    onExecuteSearch = viewModel::executeInBookSearch,
                    onStepSearch = { delta ->
                        viewModel.stepSearchResult(delta)?.let { res ->
                            parseLocator(res.locatorJson)?.let { navigatorFragment?.go(it, animated = true) }
                        }
                    },
                    onSelectSearchResult = { idx, res ->
                        viewModel.selectSearchResult(idx)
                        viewModel.closeSheet()
                        parseLocator(res.locatorJson)?.let { navigatorFragment?.go(it, animated = true) }
                    },
                    onToggleApplyToBook = viewModel::setApplyToBookOnly,
                    onUpdatePreferences = viewModel::updatePreferences,
                    onImportCustomFont = viewModel::importCustomFont,
                    onResetPreferences = viewModel::resetPreferencesToDefault,
                    onRenameBookmark = viewModel::renameBookmark,
                    onDeleteBookmark = viewModel::deleteBookmark,
                    onRecolorHighlight = viewModel::updateHighlightColor,
                    onUpdateHighlightNote = viewModel::updateHighlightNote,
                    onDeleteHighlight = viewModel::deleteHighlight,
                    onSaveNote = { id, title, content -> viewModel.saveNote(id, title, content) },
                    onDeleteNote = viewModel::deleteNote,
                    onExportAnnotations = {
                        viewModel.exportAnnotationsMarkdown { title, md ->
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/markdown"
                                putExtra(Intent.EXTRA_SUBJECT, "$title — Annotations")
                                putExtra(Intent.EXTRA_TEXT, md)
                            }
                            startActivity(Intent.createChooser(share, "Export annotations"))
                        }
                    },
                    onHighlightSelection = { color ->
                        viewModel.createHighlight(color)
                        navigatorFragment?.clearSelection()
                    },
                    onAddNoteToSelection = { showNoteEditorForSelection = true },
                    onDefineSelection = {
                        val sel = uiState.pendingSelection ?: return@ReaderScreenRoot
                        viewModel.lookupWord(sel.text)
                    },
                    onCopySelection = {
                        val sel = uiState.pendingSelection ?: return@ReaderScreenRoot
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Vellum Quote", sel.text))
                        viewModel.onTextSelected(null)
                        navigatorFragment?.clearSelection()
                    },
                    onShareSelection = {
                        val sel = uiState.pendingSelection ?: return@ReaderScreenRoot
                        val title = uiState.book?.title.orEmpty()
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "“${sel.text}”\n— $title")
                        }
                        startActivity(Intent.createChooser(share, "Share quote"))
                        viewModel.onTextSelected(null)
                    },
                    onTranslateSelection = {
                        val sel = uiState.pendingSelection ?: return@ReaderScreenRoot
                        openExternalSafeUrl("https://translate.google.com/?sl=auto&tl=en&text=${URLEncoder.encode(sel.text.take(400), "UTF-8")}")
                    },
                    onWikiSelection = { query ->
                        openExternalSafeUrl("https://en.wikipedia.org/wiki/Special:Search?search=${URLEncoder.encode(query.take(120), "UTF-8")}")
                    },
                    onDismissSelection = {
                        viewModel.onTextSelected(null)
                        navigatorFragment?.clearSelection()
                    },
                    onSaveVocabulary = { entry ->
                        viewModel.saveWordToVocabulary(entry, uiState.pendingSelection?.text)
                    },
                    onDismissBanner = viewModel::dismissChapterBanner,
                    onTtsToggleOrStart = { handleTtsPlayToggle() },
                    onTtsPrev = { ttsService?.previousParagraph() },
                    onTtsNext = { ttsService?.nextParagraph() },
                    onTtsStop = { ttsService?.stopNarration() },
                    onTtsSpeed = { sp ->
                        ttsService?.setSpeed(sp)
                        viewModel.updatePreferences { it.copy(ttsSpeed = sp) }
                    },
                    onTtsVoice = { v ->
                        ttsService?.setVoice(v)
                        viewModel.updatePreferences { it.copy(ttsVoiceName = v) }
                    },
                )

                if (showNoteEditorForSelection && uiState.pendingSelection != null) {
                    var noteBody by remember { mutableStateOf("") }
                    var selColor by remember { mutableStateOf(HighlightColor.AMBER) }
                    AlertDialog(
                        onDismissRequest = { showNoteEditorForSelection = false },
                        title = { Text("Add Note to Passage", style = VellumTheme.typography.bookTitle) },
                        text = {
                            Column {
                                Text(
                                    "“${uiState.pendingSelection!!.text.take(100)}”",
                                    style = VellumTheme.typography.caption,
                                    color = VellumTheme.colors.textSecondary,
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = noteBody,
                                    onValueChange = { noteBody = it },
                                    label = { Text("Your note") },
                                    minLines = 3,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        },
                        confirmButton = {
                            VellumPrimaryButton("Save", onClick = {
                                viewModel.createHighlight(selColor, noteBody)
                                showNoteEditorForSelection = false
                                navigatorFragment?.clearSelection()
                            })
                        },
                        dismissButton = {
                            TextButton(onClick = { showNoteEditorForSelection = false }) { Text("Cancel") }
                        },
                    )
                }
            }
        }
    }

    private fun attachReadiumNavigator(
        handle: ReadiumPublicationHandle,
        initialLocatorJson: String?,
    ) {
        if (navigatorAttached || isFinishing || isDestroyed) return
        val prefs = viewModel.uiState.value.preferences
        val initialLocator = initialLocatorJson?.let(::parseLocator)
        val initialEnginePrefs = styleMapper.toEnginePreferences(prefs, null)
        val factory = EpubNavigatorFactory(handle.publication)
        val config = EpubNavigatorFragment.Configuration(
            servedAssets = listOf("fonts/.*"),
            shouldApplyInsetsPadding = false,
            selectionActionModeCallback = buildSelectionActionModeCallback(),
        )
        val fragmentFactory = factory.createFragmentFactory(
            initialLocator = initialLocator,
            initialPreferences = initialEnginePrefs,
            listener = this,
            configuration = config,
        )
        supportFragmentManager.fragmentFactory = fragmentFactory
        val frag = fragmentFactory.instantiate(classLoader, EpubNavigatorFragment::class.java.name) as EpubNavigatorFragment
        navigatorFragment = frag

        val containerView = findViewById<View?>(fragmentContainerId)
        if (containerView != null) {
            commitNavigatorFragment(frag)
        } else {
            window.decorView.post {
                if (!isFinishing && !isDestroyed && !navigatorAttached) {
                    commitNavigatorFragment(frag)
                }
            }
        }
    }

    private fun commitNavigatorFragment(frag: EpubNavigatorFragment) {
        if (navigatorAttached || findViewById<View?>(fragmentContainerId) == null) return
        navigatorAttached = true
        supportFragmentManager.beginTransaction()
            .replace(fragmentContainerId, frag, TAG_EPUB_NAV)
            .commitAllowingStateLoss()

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                frag.currentLocator.collect { locator ->
                    val handle = viewModel.getPublicationHandle() as? ReadiumPublicationHandle
                    val chapterIdx = handle?.publication?.readingOrder?.indexOfFirst {
                        it.href.toString().substringBefore('#') == locator.href.toString().substringBefore('#')
                    }?.coerceAtLeast(0) ?: 0
                    viewModel.onLocatorChanged(
                        locatorJson = locator.toJSON().toString(),
                        chapterIndex = chapterIdx,
                        chapterTitle = locator.title,
                        progression = locator.locations.totalProgression?.toFloat() ?: 0f,
                        position = locator.locations.position ?: 0,
                    )
                }
            }
        }

        frag.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                val width = window.decorView.width.takeIf { it > 0 } ?: return false
                val xRatio = event.point.x / width.toFloat()
                val tapZones = viewModel.uiState.value.preferences.tapZonesEnabled
                return when {
                    tapZones && xRatio < 0.24f -> {
                        lifecycleScope.launch { frag.goBackward(animated = true) }
                        true
                    }
                    tapZones && xRatio > 0.76f -> {
                        lifecycleScope.launch { frag.goForward(animated = true) }
                        true
                    }
                    else -> {
                        viewModel.toggleControls()
                        true
                    }
                }
            }
        })
    }

    private fun applyHighlightDecorations(nav: EpubNavigatorFragment, highlights: List<Highlight>) {
        val decorations = highlights.mapNotNull { hl ->
            val loc = parseLocator(hl.locatorJson) ?: return@mapNotNull null
            val style = Decoration.Style.Highlight(tint = hl.color.hex.toInt())
            Decoration(id = hl.id, locator = loc, style = style)
        }
        lifecycleScope.launch {
            runCatching { nav.applyDecorations(decorations, "highlights") }
        }
    }

    private fun buildSelectionActionModeCallback(): ActionMode.Callback = object : ActionMode.Callback {
        override fun onCreateActionMode(mode: ActionMode, menu: Menu): Boolean {
            menu.add(0, MENU_HIGHLIGHT, 0, "Highlight / Note")
            menu.add(0, MENU_DEFINE, 1, "Define")
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode, menu: Menu): Boolean = false

        override fun onActionItemClicked(mode: ActionMode, item: MenuItem): Boolean {
            lifecycleScope.launch {
                val selection = navigatorFragment?.currentSelection() ?: return@launch
                val selectedText = selection.locator.text.highlight.orEmpty().trim()
                if (selectedText.isNotBlank()) {
                    val state = viewModel.uiState.value
                    viewModel.onTextSelected(
                        PendingSelection(
                            text = selectedText,
                            locatorJson = selection.locator.toJSON().toString(),
                            chapterTitle = selection.locator.title ?: state.currentChapterTitle,
                            chapterIndex = state.currentChapterIndex,
                            progress = selection.locator.locations.totalProgression?.toFloat() ?: state.progress,
                        ),
                    )
                    if (item.itemId == MENU_DEFINE) {
                        viewModel.lookupWord(selectedText)
                    }
                }
                mode.finish()
            }
            return item.itemId == MENU_HIGHLIGHT || item.itemId == MENU_DEFINE
        }

        override fun onDestroyActionMode(mode: ActionMode) = Unit
    }

    private fun handleTtsPlayToggle() {
        val svc = ttsService ?: return
        val curTts = ttsStateFlow.value
        val state = viewModel.uiState.value
        val book = state.book ?: return

        if (curTts.isPlaying) {
            svc.pause()
        } else if (curTts.isPaused && curTts.bookId == book.id && curTts.chapterIndex == state.currentChapterIndex) {
            svc.resume()
        } else {
            lifecycleScope.launch {
                val paragraphs = viewModel.loadChapterParagraphs(state.currentChapterIndex)
                svc.startReading(
                    bookId = book.id,
                    bookTitle = book.title,
                    chapterTitle = state.currentChapterTitle ?: "Chapter ${state.currentChapterIndex + 1}",
                    chapterIndex = state.currentChapterIndex,
                    paragraphs = paragraphs,
                    speed = state.preferences.ttsSpeed,
                    voiceName = state.preferences.ttsVoiceName,
                )
            }
        }
    }

    private fun jumpRelativeChapter(delta: Int) {
        val handle = viewModel.getPublicationHandle() as? ReadiumPublicationHandle ?: return
        val next = (viewModel.uiState.value.currentChapterIndex + delta)
            .coerceIn(0, (handle.chapterCount - 1).coerceAtLeast(0))
        handle.publication.readingOrder.getOrNull(next)?.let { link ->
            navigatorFragment?.go(link, animated = true)
        }
    }

    private fun applyWindowPreferences(prefs: ReaderPreferences) {
        if (prefs.keepScreenAwake) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val lp = window.attributes
        lp.screenBrightness = if (prefs.brightness >= 0f) prefs.brightness.coerceIn(0.05f, 1f)
        else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = lp

        requestedOrientation = when (prefs.orientationLock) {
            OrientationLock.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            OrientationLock.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            OrientationLock.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }

        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = !prefs.effectiveIsDark
        controller.isAppearanceLightNavigationBars = !prefs.effectiveIsDark
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (prefs.fullScreen && !viewModel.uiState.value.controlsVisible) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun openExternalSafeUrl(url: String) {
        if (!ZipSafety.isSafeExternalUrl(url)) return
        runCatching {
            CustomTabsIntent.Builder().build().launchUrl(this, Uri.parse(url))
        }
    }

    private fun parseLocator(jsonStr: String): Locator? =
        runCatching { Locator.fromJSON(JSONObject(jsonStr)) }.getOrNull()

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (viewModel.uiState.value.preferences.volumeKeyNavigation) {
            when (keyCode) {
                KeyEvent.KEYCODE_VOLUME_DOWN -> {
                    lifecycleScope.launch { navigatorFragment?.goForward(animated = true) }
                    return true
                }
                KeyEvent.KEYCODE_VOLUME_UP -> {
                    lifecycleScope.launch { navigatorFragment?.goBackward(animated = true) }
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onExternalLinkActivated(url: AbsoluteUrl) {
        openExternalSafeUrl(url.toString())
    }

    override fun onResume() {
        super.onResume()
        viewModel.resetSessionClock()
    }

    override fun onPause() {
        viewModel.flushReadingSession()
        super.onPause()
    }

    override fun onDestroy() {
        if (ttsBound) {
            runCatching { unbindService(ttsConnection) }
            ttsBound = false
        }
        super.onDestroy()
    }

    private class SafeFallbackFragmentFactory : FragmentFactory() {
        override fun instantiate(classLoader: ClassLoader, className: String): Fragment {
            return if (className == EpubNavigatorFragment::class.java.name) Fragment()
            else super.instantiate(classLoader, className)
        }
    }

    companion object {
        const val EXTRA_BOOK_ID = "extra_book_id"
        private const val TAG_EPUB_NAV = "vellum_epub_navigator"
        private const val MENU_HIGHLIGHT = 1001
        private const val MENU_DEFINE = 1002

        fun createIntent(context: Context, bookId: String): Intent =
            Intent(context, ReaderActivity::class.java).apply {
                putExtra(EXTRA_BOOK_ID, bookId)
            }
    }
}

@Composable
private fun ReaderScreenRoot(
    uiState: ReaderUiState,
    ttsState: TtsPlaybackState,
    containerId: Int,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenSheet: (ReaderSheet) -> Unit,
    onCloseSheet: () -> Unit,
    onSeekProgression: (Float) -> Unit,
    onPrevChapter: () -> Unit,
    onNextChapter: () -> Unit,
    onSelectToc: (app.vellum.reader.core.model.TocItem) -> Unit,
    onJumpToLocatorJson: (String) -> Unit,
    onUpdateSearchQuery: (String) -> Unit,
    onExecuteSearch: () -> Unit,
    onStepSearch: (Int) -> Unit,
    onSelectSearchResult: (Int, app.vellum.reader.core.model.InBookSearchResult) -> Unit,
    onToggleApplyToBook: (Boolean) -> Unit,
    onUpdatePreferences: ((ReaderPreferences) -> ReaderPreferences) -> Unit,
    onImportCustomFont: (Uri) -> Unit,
    onResetPreferences: () -> Unit,
    onRenameBookmark: (String, String) -> Unit,
    onDeleteBookmark: (String) -> Unit,
    onRecolorHighlight: (String, HighlightColor) -> Unit,
    onUpdateHighlightNote: (String, String?) -> Unit,
    onDeleteHighlight: (String) -> Unit,
    onSaveNote: (String?, String?, String) -> Unit,
    onDeleteNote: (String) -> Unit,
    onExportAnnotations: () -> Unit,
    onHighlightSelection: (HighlightColor) -> Unit,
    onAddNoteToSelection: () -> Unit,
    onDefineSelection: () -> Unit,
    onCopySelection: () -> Unit,
    onShareSelection: () -> Unit,
    onTranslateSelection: () -> Unit,
    onWikiSelection: (String) -> Unit,
    onDismissSelection: () -> Unit,
    onSaveVocabulary: (app.vellum.reader.core.model.DictionaryEntry) -> Unit,
    onDismissBanner: () -> Unit,
    onTtsToggleOrStart: () -> Unit,
    onTtsPrev: () -> Unit,
    onTtsNext: () -> Unit,
    onTtsStop: () -> Unit,
    onTtsSpeed: (Float) -> Unit,
    onTtsVoice: (String?) -> Unit,
) {
    val bg = Color(uiState.preferences.effectiveBackgroundHex)
    val fg = Color(uiState.preferences.effectiveTextHex)

    Box(modifier = Modifier.fillMaxSize().background(bg)) {
        // Real Readium EpubNavigatorFragment host
        AndroidView(
            factory = { ctx ->
                FrameLayout(ctx).apply { id = containerId }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = if (uiState.preferences.showHeader) 30.dp else 0.dp,
                    bottom = if (uiState.preferences.showFooter) 28.dp else 0.dp,
                ),
        )

        // Loading / Error States
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().background(bg), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = VellumTheme.colors.accent, strokeWidth = 2.5.dp)
            }
        } else if (uiState.error != null) {
            Box(Modifier.fillMaxSize().background(VellumTheme.colors.background), contentAlignment = Alignment.Center) {
                VellumErrorState(
                    title = "Unable to open book",
                    message = uiState.error,
                    retryLabel = "Try Again",
                    onRetry = onRetry,
                    icon = Icons.Outlined.ErrorOutline,
                )
            }
        }

        // Subtle persistent reading header/footer
        if (!uiState.isLoading && uiState.error == null) {
            ReaderPersistentHeaderFooter(
                state = uiState,
                readerTextColor = fg,
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            )
        }

        // Chapter completion subtle feedback pill
        AnimatedVisibility(
            visible = uiState.chapterCompletionBanner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 56.dp),
        ) {
            Surface(
                onClick = onDismissBanner,
                shape = RoundedCornerShape(20.dp),
                color = VellumTheme.colors.surfaceElevated,
                shadowElevation = 4.dp,
            ) {
                Text(
                    text = uiState.chapterCompletionBanner.orEmpty(),
                    style = VellumTheme.typography.metadata,
                    color = VellumTheme.colors.textPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        // Distraction-free Top Controls Bar
        ReaderTopControlsBar(
            visible = uiState.controlsVisible,
            title = uiState.book?.title.orEmpty(),
            chapterTitle = uiState.currentChapterTitle,
            isBookmarked = uiState.isCurrentLocationBookmarked,
            onBack = onBack,
            onToggleBookmark = onToggleBookmark,
            onOpenTts = { onOpenSheet(ReaderSheet.TTS) },
            onOpenSearch = { onOpenSheet(ReaderSheet.SEARCH) },
            onOpenToc = { onOpenSheet(ReaderSheet.TOC) },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.statusBars),
        )

        // Bottom Stack: TTS Mini Player, Text Selection Toolbar, Controls Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars),
        ) {
            if (uiState.pendingSelection != null) {
                TextSelectionActionBar(
                    selection = uiState.pendingSelection,
                    onHighlight = onHighlightSelection,
                    onAddNote = onAddNoteToSelection,
                    onDefine = onDefineSelection,
                    onCopy = onCopySelection,
                    onShare = onShareSelection,
                    onTranslate = onTranslateSelection,
                    onWikipedia = { onWikiSelection(uiState.pendingSelection.text) },
                    onDismiss = onDismissSelection,
                )
                Spacer(Modifier.height(8.dp))
            }

            if (ttsState.isActive && uiState.activeSheet != ReaderSheet.TTS) {
                TtsMiniPlayerBar(
                    ttsState = ttsState,
                    onTogglePlayPause = onTtsToggleOrStart,
                    onOpenFullPlayer = { onOpenSheet(ReaderSheet.TTS) },
                    onStop = onTtsStop,
                )
            }

            ReaderBottomControlsBar(
                visible = uiState.controlsVisible,
                progress = uiState.progress,
                currentChapterTitle = uiState.currentChapterTitle,
                currentPosition = uiState.currentPosition,
                totalPositions = uiState.totalPositions,
                onSeekProgression = onSeekProgression,
                onPrevChapter = onPrevChapter,
                onNextChapter = onNextChapter,
                onOpenToc = { onOpenSheet(ReaderSheet.TOC) },
                onOpenAnnotations = { onOpenSheet(ReaderSheet.ANNOTATIONS) },
                onOpenSettings = { onOpenSheet(ReaderSheet.SETTINGS) },
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 88.dp),
        )
    }

    // Active Modal Bottom Sheets
    when (uiState.activeSheet) {
        ReaderSheet.TOC -> TocSheet(
            toc = uiState.toc,
            currentChapterIndex = uiState.currentChapterIndex,
            onSelectChapter = onSelectToc,
            onDismiss = onCloseSheet,
        )
        ReaderSheet.SEARCH -> InBookSearchSheet(
            query = uiState.searchQuery,
            isSearching = uiState.isSearching,
            results = uiState.searchResults,
            activeIndex = uiState.activeSearchIndex,
            onQueryChange = onUpdateSearchQuery,
            onSearch = onExecuteSearch,
            onStep = onStepSearch,
            onSelectResult = onSelectSearchResult,
            onDismiss = onCloseSheet,
        )
        ReaderSheet.ANNOTATIONS -> AnnotationsSheet(
            bookmarks = uiState.bookmarks,
            highlights = uiState.highlights,
            notes = uiState.notes,
            onJumpToLocator = onJumpToLocatorJson,
            onRenameBookmark = onRenameBookmark,
            onDeleteBookmark = onDeleteBookmark,
            onRecolorHighlight = onRecolorHighlight,
            onUpdateHighlightNote = onUpdateHighlightNote,
            onDeleteHighlight = onDeleteHighlight,
            onSaveNote = onSaveNote,
            onDeleteNote = onDeleteNote,
            onExportMarkdown = onExportAnnotations,
            onDismiss = onCloseSheet,
        )
        ReaderSheet.SETTINGS -> ReadingSettingsSheet(
            preferences = uiState.preferences,
            applyToBookOnly = uiState.applyToBookOnly,
            customFonts = uiState.customFonts,
            onToggleApplyToBook = onToggleApplyToBook,
            onUpdatePreferences = onUpdatePreferences,
            onImportCustomFont = onImportCustomFont,
            onResetToDefault = onResetPreferences,
            onDismiss = onCloseSheet,
        )
        ReaderSheet.DICTIONARY -> DictionarySheet(
            entry = uiState.dictionaryEntry,
            isLoading = uiState.isLookingUpWord,
            onlineEnabled = uiState.onlineDictionaryEnabled,
            onSaveVocabulary = onSaveVocabulary,
            onLookupWikipedia = onWikiSelection,
            onDismiss = onCloseSheet,
        )
        ReaderSheet.TTS -> TtsPlayerSheet(
            ttsState = ttsState,
            onStartOrToggle = onTtsToggleOrStart,
            onPrevParagraph = onTtsPrev,
            onNextParagraph = onTtsNext,
            onStop = onTtsStop,
            onSpeedChange = onTtsSpeed,
            onVoiceChange = onTtsVoice,
            onDismiss = onCloseSheet,
        )
        ReaderSheet.NONE -> Unit
    }
}

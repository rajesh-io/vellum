package app.vellum.reader

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.AutoGraph
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.vellum.reader.core.datastore.VellumPreferencesDataSource
import app.vellum.reader.core.designsystem.VellumBottomBar
import app.vellum.reader.core.designsystem.VellumNavItem
import app.vellum.reader.core.designsystem.VellumTheme
import app.vellum.reader.core.epub.EpubImportManager
import app.vellum.reader.core.model.AppSettings
import app.vellum.reader.feature.collections.CollectionsRoute
import app.vellum.reader.feature.library.LibraryRoute
import app.vellum.reader.feature.reader.ReaderActivity
import app.vellum.reader.feature.settings.SettingsRoute
import app.vellum.reader.feature.statistics.StatisticsRoute
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

@Serializable data object LibraryDestination
@Serializable data object CollectionsDestination
@Serializable data object StatisticsDestination
@Serializable data object SettingsDestination

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var preferencesDataSource: VellumPreferencesDataSource
    @Inject lateinit var epubImportManager: EpubImportManager

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        handleIncomingEpubIntent(intent)

        setContent {
            val settings by preferencesDataSource.appSettings.collectAsStateWithLifecycle(AppSettings())
            VellumTheme(
                themeMode = settings.themeMode,
                accentPalette = settings.accentPalette,
                useDynamicColor = settings.useDynamicColor,
                reducedMotion = settings.reducedMotion,
            ) {
                val isDark = VellumTheme.colors.isDark
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }

                VellumAppShell(
                    onOpenBook = { bookId ->
                        startActivity(ReaderActivity.createIntent(this, bookId))
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingEpubIntent(intent)
    }

    private fun handleIncomingEpubIntent(intent: Intent?) {
        if (intent == null) return
        val uris = mutableListOf<Uri>()
        when (intent.action) {
            Intent.ACTION_VIEW -> intent.data?.let(uris::add)
            Intent.ACTION_SEND -> {
                val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                streamUri?.let(uris::add)
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list: ArrayList<Uri>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                list?.let(uris::addAll)
            }
        }
        if (uris.isNotEmpty()) {
            lifecycleScope.launch {
                val results = epubImportManager.importUris(uris)
                if (intent.action == Intent.ACTION_VIEW && results.size == 1) {
                    results.first().bookId?.let { bookId ->
                        startActivity(ReaderActivity.createIntent(this@MainActivity, bookId))
                    }
                }
            }
        }
    }
}

@Composable
private fun VellumAppShell(
    onOpenBook: (String) -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val colors = VellumTheme.colors

    val navItems = listOf(
        VellumNavItem("Library", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
        VellumNavItem("Collections", Icons.Filled.CollectionsBookmark, Icons.Outlined.CollectionsBookmark),
        VellumNavItem("Statistics", Icons.Filled.AutoGraph, Icons.Outlined.AutoGraph),
        VellumNavItem("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
    )

    val routes = listOf<Any>(
        LibraryDestination,
        CollectionsDestination,
        StatisticsDestination,
        SettingsDestination,
    )

    val selectedIndex = when {
        currentDest?.hasRoute<CollectionsDestination>() == true -> 1
        currentDest?.hasRoute<StatisticsDestination>() == true -> 2
        currentDest?.hasRoute<SettingsDestination>() == true -> 3
        else -> 0
    }

    fun navigateTo(index: Int) {
        navController.navigate(routes[index]) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                NavigationRail(
                    containerColor = colors.surface,
                    modifier = Modifier.fillMaxHeight(),
                ) {
                    navItems.forEachIndexed { idx, item ->
                        NavigationRailItem(
                            selected = selectedIndex == idx,
                            onClick = { navigateTo(idx) },
                            icon = {
                                Icon(
                                    imageVector = if (selectedIndex == idx) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label,
                                )
                            },
                            label = { Text(item.label, style = VellumTheme.typography.metadata) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = colors.accent,
                                selectedTextColor = colors.textPrimary,
                                indicatorColor = colors.accentContainer,
                                unselectedIconColor = colors.textSecondary,
                                unselectedTextColor = colors.textSecondary,
                            ),
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    VellumNavHost(navController, onOpenBook) { navigateTo(3) }
                }
            }
        } else {
            Scaffold(
                containerColor = colors.background,
                bottomBar = {
                    VellumBottomBar(
                        items = navItems,
                        selectedIndex = selectedIndex,
                        onSelect = ::navigateTo,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .padding(bottom = innerPadding.calculateBottomPadding()),
                ) {
                    VellumNavHost(navController, onOpenBook) { navigateTo(3) }
                }
            }
        }
    }
}

@Composable
private fun VellumNavHost(
    navController: androidx.navigation.NavHostController,
    onOpenBook: (String) -> Unit,
    onOpenSettings: () -> Unit,
) {
    NavHost(
        navController = navController,
        startDestination = LibraryDestination,
    ) {
        composable<LibraryDestination> {
            LibraryRoute(
                onOpenBook = onOpenBook,
                onOpenSettings = onOpenSettings,
            )
        }
        composable<CollectionsDestination> {
            CollectionsRoute(onOpenBook = onOpenBook)
        }
        composable<StatisticsDestination> {
            StatisticsRoute()
        }
        composable<SettingsDestination> {
            SettingsRoute()
        }
    }
}

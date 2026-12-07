package dev.fistraction.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.fistraction.AppContainer
import dev.fistraction.platform.monitor.EnforcementService
import dev.fistraction.ui.apps.AppListMode
import dev.fistraction.ui.apps.AppListScreen
import dev.fistraction.ui.apps.AppListViewModel
import dev.fistraction.ui.calendar.CalendarScreen
import dev.fistraction.ui.components.FIcons
import dev.fistraction.ui.components.LocalReduceMotion
import dev.fistraction.ui.home.HomeActions
import dev.fistraction.ui.home.HomeScreen
import dev.fistraction.ui.levelup.LevelUpDialog
import dev.fistraction.ui.profile.AchievementsScreen
import dev.fistraction.ui.profile.HistoryScreen
import dev.fistraction.ui.profile.ProfileActions
import dev.fistraction.ui.profile.ProfileScreen
import dev.fistraction.ui.quests.QuestsScreen
import dev.fistraction.ui.session.ActiveSessionScreen
import dev.fistraction.ui.session.NewSessionScreen
import dev.fistraction.ui.session.NewSessionViewModel
import dev.fistraction.ui.settings.SettingsScreen
import dev.fistraction.ui.settings.SettingsViewModel
import dev.fistraction.ui.stats.StatsScreen
import dev.fistraction.ui.theme.Palette
import dev.fistraction.ui.welcome.WelcomeScreen
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant

private enum class Tab(val route: String, val label: String, val icon: () -> ImageVector) {
    HOME("home", "Home", { Icons.Outlined.Home }),
    QUESTS("quests", "Quests", { FIcons.Swords }),
    CALENDAR("calendar", "Calendar", { Icons.Outlined.CalendarMonth }),
    STATS("stats", "Stats", { Icons.Outlined.BarChart }),
    PROFILE("profile", "Profile", { Icons.Outlined.Person }),
}

private object Routes {
    const val APPS = "apps"
    const val EXEMPT = "apps/exempt"
    const val NEW_SESSION = "session/new"
    const val ACTIVE_SESSION = "session/active"
    const val SETTINGS = "settings"
    const val ACHIEVEMENTS = "profile/achievements"
    const val HISTORY = "profile/history"
}

@Composable
fun FistractionNavHost(container: AppContainer) {
    val context = LocalContext.current.applicationContext
    val app: AppViewModel = viewModel(
        factory = viewModelFactory { initializer { AppViewModel(container, EnforcementService.observeStatus(context)) } },
    )
    val state by app.state.collectAsStateWithLifecycle()

    if (!state.loading && !state.prefs.welcomeSeen) {
        WelcomeScreen(onEnter = { app.updatePrefs { it.copy(welcomeSeen = true) } })
        return
    }

    CompositionLocalProvider(LocalReduceMotion provides state.prefs.reduceMotion) {
        MainScaffold(container, app, state)
        LevelUpGate(app, state)
    }
}

@Composable
private fun MainScaffold(container: AppContainer, app: AppViewModel, state: AppUiState) {
    val nav = rememberNavController()
    val context = LocalContext.current
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isTab = Tab.entries.any { it.route == route }
    val openUsage = {
        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    Scaffold(
        containerColor = Palette.Background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (isTab) {
                NavigationBar(containerColor = Palette.Surface, tonalElevation = 0.dp) {
                    Tab.entries.forEach { t ->
                        NavigationBarItem(
                            selected = backStack?.destination?.hierarchy?.any { it.route == t.route } == true,
                            onClick = { nav.switchTab(t.route) },
                            icon = { Icon(t.icon(), contentDescription = null) },
                            label = { Text(t.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Palette.VioletSoft,
                                selectedTextColor = Palette.VioletSoft,
                                indicatorColor = Palette.SurfaceHigher,
                                unselectedIconColor = Palette.TextFaint,
                                unselectedTextColor = Palette.TextFaint,
                            ),
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).statusBarsPadding()) {
            NavHost(nav, startDestination = Tab.HOME.route) {
                composable(Tab.HOME.route) {
                    HomeScreen(
                        state,
                        HomeActions(
                            onStartSession = { nav.navigate(Routes.NEW_SESSION) },
                            onViewSession = { nav.navigate(Routes.ACTIVE_SESSION) },
                            onBlockedApps = { nav.navigate(Routes.APPS) },
                            onQuests = { nav.switchTab(Tab.QUESTS.route) },
                            onCalendar = { nav.switchTab(Tab.CALENDAR.route) },
                            onStats = { nav.switchTab(Tab.STATS.route) },
                            onProfile = { nav.switchTab(Tab.PROFILE.route) },
                            onSettings = { nav.navigate(Routes.SETTINGS) },
                        ),
                    )
                }
                composable(Tab.QUESTS.route) { QuestsScreen(state, onClaim = app::claim) }
                composable(Tab.CALENDAR.route) { CalendarScreen(state, onOpenUsageSettings = openUsage) }
                composable(Tab.STATS.route) { StatsScreen(state) }
                composable(Tab.PROFILE.route) {
                    ProfileScreen(
                        state,
                        ProfileActions(
                            onAchievements = { nav.navigate(Routes.ACHIEVEMENTS) },
                            onHistory = { nav.navigate(Routes.HISTORY) },
                            onSettings = { nav.navigate(Routes.SETTINGS) },
                            onRename = { name -> app.updatePrefs { it.copy(displayName = name) } },
                        ),
                    )
                }
                composable(Routes.APPS) {
                    Sub(nav) { AppListScreen(appListViewModel(container, AppListMode.BLOCK_LIST), AppListMode.BLOCK_LIST, snackbar) }
                }
                composable(Routes.EXEMPT) {
                    Sub(nav) { AppListScreen(appListViewModel(container, AppListMode.EXEMPTIONS), AppListMode.EXEMPTIONS, snackbar) }
                }
                composable(Routes.NEW_SESSION) {
                    val vm: NewSessionViewModel = viewModel(factory = viewModelFactory { initializer { NewSessionViewModel(container) } })
                    Sub(nav) {
                        NewSessionScreen(
                            vm,
                            onEditBlockList = { nav.navigate(Routes.APPS) },
                            onEditEscalation = { nav.navigate(Routes.SETTINGS) },
                            onDone = { msg ->
                                nav.popBackStack()
                                scope.launch { snackbar.showSnackbar(msg) }
                            },
                        )
                    }
                }
                composable(Routes.ACTIVE_SESSION) { Sub(nav) { ActiveSessionScreen(state) } }
                composable(Routes.SETTINGS) {
                    val vm: SettingsViewModel = viewModel(factory = viewModelFactory { initializer { SettingsViewModel(container.escalationSettings) } })
                    Sub(nav) {
                        SettingsScreen(state, app, vm, onExemptApps = { nav.navigate(Routes.EXEMPT) }, onBlockList = { nav.navigate(Routes.APPS) })
                    }
                }
                composable(Routes.ACHIEVEMENTS) { Sub(nav) { AchievementsScreen(state) } }
                composable(Routes.HISTORY) { Sub(nav) { HistoryScreen(state) } }
            }
        }
    }
}

/** Shows the level-up screen once per new level. The first computed level is recorded silently. */
@Composable
private fun LevelUpGate(app: AppViewModel, state: AppUiState) {
    val snap = state.progress ?: return
    val level = snap.level.level
    val seen = state.prefs.lastSeenLevel
    LaunchedEffect(level, seen) { if (seen == 0) app.acknowledgeLevel(level) }
    if (seen in 1 until level) {
        val recent = snap.achievements.filter { a -> a.unlockedAt?.let { Duration.between(it, Instant.now()) < Duration.ofMinutes(5) } == true }
        LevelUpDialog(from = seen, to = level, totalXp = snap.xp.total, recent = recent, onContinue = { app.acknowledgeLevel(level) })
    }
}

@Composable
private fun Sub(nav: NavHostController, content: @Composable () -> Unit) {
    // Secondary pages have no bottom bar, so they pad for the system navigation bar themselves.
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        Row(Modifier.padding(start = 8.dp, top = 4.dp)) {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = Palette.Text)
            }
        }
        content()
    }
}

@Composable
private fun appListViewModel(container: AppContainer, mode: AppListMode): AppListViewModel = viewModel(
    key = mode.name,
    factory = viewModelFactory {
        initializer { AppListViewModel(mode, container.appSelection, container.installedApps, container.sessionManager.observeCandidates()) }
    },
)

private fun NavHostController.switchTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

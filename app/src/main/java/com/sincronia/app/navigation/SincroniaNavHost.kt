package com.sincronia.app.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.compose.runtime.collectAsState
import com.sincronia.app.data.demo.DemoPreferences
import com.sincronia.app.data.sync.SyncScheduler
import com.sincronia.app.ui.agenda.AgendaScreen
import com.sincronia.app.data.settings.SettingsRepository
import com.sincronia.app.ui.permissions.PermissionsScreen
import kotlinx.coroutines.launch
import com.sincronia.app.ui.components.ItemActions
import com.sincronia.app.ui.editor.EditorScreen
import com.sincronia.app.data.edit.ItemType
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.compose.runtime.remember
import com.sincronia.app.core.auth.AccountStore
import com.sincronia.app.core.auth.AuthState
import com.sincronia.app.ui.onboarding.Onboarding
import com.sincronia.app.ui.settings.SettingsScreen
import com.sincronia.app.ui.tasks.TasksScreen
import com.sincronia.app.ui.today.TodayScreen
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.hilt.navigation.compose.hiltViewModel
import com.sincronia.app.data.settings.AppMode
import com.sincronia.app.ui.habits.HabitsScreen
import com.sincronia.app.ui.goals.GoalEditorScreen
import com.sincronia.app.ui.goals.GoalsScreen
import com.sincronia.app.ui.levels.CelebrationHost
import com.sincronia.app.ui.levels.DailySpinHost
import com.sincronia.app.ui.levels.DailySpinViewModel
import com.sincronia.app.ui.levels.SpinScreen
import com.sincronia.app.ui.levels.grayscale
import com.sincronia.app.ui.levels.LevelViewModel
import com.sincronia.app.ui.levels.LocalSkin
import com.sincronia.app.ui.levels.ThemesScreen
import com.sincronia.app.ui.levels.AppSkin
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.layout.Box
import com.sincronia.app.ui.shell.AppTopBar
import com.sincronia.app.ui.shell.ShellViewModel

@Composable
fun SincroniaNavHost(
    demoPreferences: DemoPreferences,
    accountStore: AccountStore,
    settings: SettingsRepository,
    /** Sprint 9: mode asked by the widget (Agenda or Hábitos); [onModeRequestHandled] clears it. */
    requestedMode: kotlinx.coroutines.flow.StateFlow<AppMode?> = kotlinx.coroutines.flow.MutableStateFlow(null),
    onModeRequestHandled: () -> Unit = {},
) {
    val demoEnabled by demoPreferences.enabled.collectAsState(initial = false)
    val account by accountStore.account.collectAsState(initial = null)
    val context = LocalContext.current
    // NEEDS_REAUTH keeps the local data on screen (spec 6.4, step 6).
    val signedIn = account?.authState == AuthState.AUTHORIZED || account?.authState == AuthState.NEEDS_REAUTH
    if (!demoEnabled && !signedIn) {
        Onboarding(onDemoEntered = { SyncScheduler.enqueue(context) })
        return
    }
    val permissionsSeen by settings.permissionsStepSeen.collectAsState(initial = true)
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    if (!permissionsSeen) {
        PermissionsScreen(onDone = { scope.launch { settings.markPermissionsSeen() } })
        return
    }
    // First entry after sign-in or demo, and again whenever the account changes.
    LaunchedEffect(account?.accountId, demoEnabled) {
        SyncScheduler.enqueue(context)
        SyncScheduler.schedulePeriodic(context, settings.current().syncIntervalMinutes.toLong())
        SyncScheduler.scheduleAlarmRefresh(context)
    }
    val navController = rememberNavController()
    val actions = remember(navController) {
        ItemActions(
            openEvent = { navController.navigate("editor?type=${ItemType.EVENT}&id=$it") },
            openTask = { navController.navigate("editor?type=${ItemType.TASK}&id=$it") },
            newItem = { date, type, list ->
                navController.navigate("editor?type=${type.orEmpty()}&date=$date&list=${list.orEmpty()}")
            },
        )
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val shell: ShellViewModel = hiltViewModel()
    // Sprint 3: wait for the saved mode, so the app opens straight in it.
    val mode = shell.mode.collectAsState().value ?: return
    val photo by shell.photo.collectAsState()
    val profileName by shell.profileName.collectAsState()
    val startRoute = remember { mode.route }
    val agendaRoutes = remember { TopLevelDestination.entries.map { it.route } }
    val route = currentDestination?.route
    // The top bar belongs to the main screens of each mode; the editor and Perfil use the whole screen.
    val onMainScreen = route == null || route == Routes.HABITS || route == Routes.GOALS || route in agendaRoutes
    val switchMode: (AppMode) -> Unit = { next ->
        shell.setMode(next)
        navController.navigate(next.route) {
            popUpTo(navController.graph.id) { inclusive = true }
            launchSingleTop = true
        }
    }
    // Sprint 9: the widget asks for a mode; the same switch as dragging the title, also with the app already open.
    val requested by requestedMode.collectAsState()
    LaunchedEffect(requested) {
        val next = requested ?: return@LaunchedEffect
        if (next != mode || route != next.route) switchMode(next)
        onModeRequestHandled()
    }

    // Sprint 8: the theme in use (shapes and drawings only) and the level, read by the screens.
    val levels: LevelViewModel = hiltViewModel()
    val levelState by levels.state.collectAsState()
    val taskValues by levels.taskValues.collectAsState()
    CompositionLocalProvider(LocalSkin provides (levelState?.skin ?: AppSkin.DEFAULT),
        com.sincronia.app.ui.components.LocalTaskXp provides taskValues) {
    // Sprint 12: with the roulette open, the app behind turns gray (Android 12+; older ones only get the dark veil).
    val spin: DailySpinViewModel = hiltViewModel()
    val spinScreen by spin.screen.collectAsState()
    val grayBehind = onMainScreen && spinScreen !is SpinScreen.Hidden
    Box(Modifier.fillMaxSize()) {
    Scaffold(
        modifier = Modifier.fillMaxSize().then(if (grayBehind) Modifier.grayscale() else Modifier),
        topBar = {
            if (onMainScreen) {
                AppTopBar(
                    mode = mode,
                    onModeChange = switchMode,
                    photo = photo?.asImageBitmap(),
                    profileName = profileName,
                    onOpenProfile = { navController.navigate(Routes.PROFILE) { launchSingleTop = true } },
                    level = levelState?.level,
                )
            }
        },
        bottomBar = {
            if (onMainScreen && mode == AppMode.AGENDA) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { destination ->
                        val label = stringResource(destination.labelRes)
                        NavigationBarItem(
                            selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true,
                            onClick = {
                                navController.navigate(destination.route) {
                                    // Hoje is the root of the Agenda mode (start of the app, or the target of a mode switch).
                                    popUpTo(TopLevelDestination.TODAY.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            // O rótulo ao lado já descreve o ícone para o leitor de tela.
                            icon = { Icon(painterResource(destination.iconRes), contentDescription = null) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = startRoute,
            modifier = Modifier.padding(innerPadding),
            // Sprint 3: switching modes slides the screen sideways; Sprint 7: in the order Agenda, Hábitos,
            // Metas (a later mode comes from the right). Everything else keeps the default fade of Navigation.
            enterTransition = {
                when (modeSwitch(initialState.destination.route, targetState.destination.route)) {
                    true -> slideInHorizontally(modeSlide) { it } + fadeIn(modeFade)
                    false -> slideInHorizontally(modeSlide) { -it } + fadeIn(modeFade)
                    null -> fadeIn(tween(700))
                }
            },
            exitTransition = {
                when (modeSwitch(initialState.destination.route, targetState.destination.route)) {
                    true -> slideOutHorizontally(modeSlide) { -it / 3 } + fadeOut(modeFade)
                    false -> slideOutHorizontally(modeSlide) { it / 3 } + fadeOut(modeFade)
                    null -> fadeOut(tween(700))
                }
            },
        ) {
            composable(TopLevelDestination.TODAY.route) { TodayScreen(actions) }
            composable(TopLevelDestination.AGENDA.route) { AgendaScreen(actions) }
            composable(TopLevelDestination.TASKS.route) { TasksScreen(actions) }
            composable(Routes.HABITS) {
                HabitsScreen(
                    onOpenGoals = { switchMode(AppMode.GOALS) },
                    onNewGoal = { habit -> navController.navigate("goal?habit=$habit") },
                )
            }
            composable(Routes.GOALS) {
                GoalsScreen(
                    onOpenGoal = { id -> navController.navigate(if (id == null) "goal" else "goal?id=$id") },
                    onGoHabits = { switchMode(AppMode.HABITS) },
                )
            }
            composable(
                Routes.GOAL_EDITOR,
                arguments = listOf("id", "habit").map { name ->
                    navArgument(name) { type = NavType.StringType; nullable = true; defaultValue = null }
                },
            ) { GoalEditorScreen(onClose = { navController.popBackStack() }) }
            composable(
                Routes.EDITOR,
                arguments = listOf("type", "id", "date", "list").map { name ->
                    navArgument(name) { type = NavType.StringType; nullable = true; defaultValue = null }
                },
            ) { EditorScreen(onClose = { navController.popBackStack() }) }
            composable(Routes.PROFILE) {
                SettingsScreen(onBack = { navController.popBackStack() },
                    onOpenThemes = { navController.navigate(Routes.THEMES) { launchSingleTop = true } })
            }
            composable(Routes.THEMES) { ThemesScreen(onBack = { navController.popBackStack() }) }
        }
    }
    CelebrationHost(levels)
    // Sprint 12: the daily roulette, over everything, on the main screens only.
    DailySpinHost(enabled = onMainScreen, viewModel = spin)
    }
    }
}

private val modeSlide = tween<IntOffset>(450)
private val modeFade = tween<Float>(450)

/** First screen of each mode (Hoje is the root of the Agenda mode). */
private val AppMode.route: String
    get() = when (this) {
        AppMode.AGENDA -> TopLevelDestination.TODAY.route
        AppMode.HABITS -> Routes.HABITS
        AppMode.GOALS -> Routes.GOALS
    }

/** The mode a main screen belongs to; null for the editors and Perfil, which belong to no mode. */
private fun modeOf(route: String?): AppMode? = when (route) {
    Routes.HABITS -> AppMode.HABITS
    Routes.GOALS -> AppMode.GOALS
    in TopLevelDestination.entries.map { it.route } -> AppMode.AGENDA
    else -> null
}

/** When the navigation goes from one mode to another: true when moving forward (to a later mode); null otherwise. */
private fun modeSwitch(from: String?, to: String?): Boolean? {
    val fromMode = modeOf(from) ?: return null
    val toMode = modeOf(to) ?: return null
    return if (toMode == fromMode) null else toMode.ordinal > fromMode.ordinal
}

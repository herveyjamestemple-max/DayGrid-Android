package com.daygrid.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.daygrid.app.R
import com.daygrid.app.ui.calendar.CalendarScreen
import com.daygrid.app.ui.calendar.CalendarViewModel
import com.daygrid.app.ui.habits.HabitsScreen
import com.daygrid.app.ui.habits.HabitsViewModel
import com.daygrid.app.ui.home.HomeScreen
import com.daygrid.app.ui.home.HomeViewModel
import com.daygrid.app.ui.settings.SettingsScreen
import com.daygrid.app.ui.settings.SettingsViewModel
import com.daygrid.app.ui.statistics.StatisticsScreen
import com.daygrid.app.ui.statistics.StatisticsViewModel
import com.daygrid.app.ui.tasks.TasksViewModel
import androidx.lifecycle.viewmodel.compose.viewModel

object Routes {
    const val HOME = "home"
    const val HABITS = "habits?tab={tab}&create={create}"
    const val CALENDAR = "calendar"
    const val STATISTICS = "statistics"
    const val SETTINGS = "settings"
    const val GUIDE = "guide"
    const val ASSISTANT = "assistant"

    fun habits(initialTab: String = "habits", create: Boolean = false) =
        "habits?tab=$initialTab&create=$create"
}

private data class BottomDestination(
    val route: String,
    val labelRes: Int,
    val icon: @Composable () -> Unit
)

@Composable
fun DayGridNavigation(
    factory: ViewModelProvider.Factory,
    animateTransitions: Boolean = true
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val destinations = listOf(
        BottomDestination(Routes.HOME, R.string.nav_home, {
            Icon(Icons.Default.Home, contentDescription = null)
        }),
        BottomDestination(Routes.HABITS, R.string.nav_habits, {
            Icon(painterResource(R.drawable.ic_habit), contentDescription = null)
        }),
        BottomDestination(Routes.CALENDAR, R.string.nav_calendar, {
            Icon(painterResource(R.drawable.ic_calendar), contentDescription = null)
        }),
        BottomDestination(Routes.STATISTICS, R.string.nav_statistics, {
            Icon(painterResource(R.drawable.ic_statistics), contentDescription = null)
        }),
        BottomDestination(Routes.SETTINGS, R.string.nav_settings, {
            Icon(Icons.Default.Settings, contentDescription = null)
        })
    )

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            NavigationBar {
                destinations.forEach { destination ->
                    val selected = currentRoute == destination.route ||
                        (destination.route == Routes.HABITS && currentRoute?.startsWith("habits") == true)
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateTopLevel(destination.route) },
                        icon = destination.icon,
                        label = { Text(androidx.compose.ui.res.stringResource(destination.labelRes)) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
            // Motion system (2.0): consistent fade + subtle horizontal slide,
            // disabled entirely when the user turned animations off.
            enterTransition = {
                if (animateTransitions) {
                    androidx.compose.animation.fadeIn(
                        androidx.compose.animation.core.tween(220)
                    ) + androidx.compose.animation.slideInHorizontally(
                        androidx.compose.animation.core.tween(260)
                    ) { it / 8 }
                } else {
                    androidx.compose.animation.EnterTransition.None
                }
            },
            exitTransition = {
                if (animateTransitions) {
                    androidx.compose.animation.fadeOut(
                        androidx.compose.animation.core.tween(180)
                    )
                } else {
                    androidx.compose.animation.ExitTransition.None
                }
            },
            popEnterTransition = {
                if (animateTransitions) {
                    androidx.compose.animation.fadeIn(
                        androidx.compose.animation.core.tween(220)
                    ) + androidx.compose.animation.slideInHorizontally(
                        androidx.compose.animation.core.tween(260)
                    ) { -it / 8 }
                } else {
                    androidx.compose.animation.EnterTransition.None
                }
            },
            popExitTransition = {
                if (animateTransitions) {
                    androidx.compose.animation.fadeOut(
                        androidx.compose.animation.core.tween(180)
                    ) + androidx.compose.animation.slideOutHorizontally(
                        androidx.compose.animation.core.tween(260)
                    ) { it / 8 }
                } else {
                    androidx.compose.animation.ExitTransition.None
                }
            }
        ) {
            composable(Routes.HOME) {
                val homeVm: HomeViewModel = viewModel(factory = factory)
                HomeScreen(
                    viewModel = homeVm,
                    onNavigateToHabits = { navigateTopLevel(Routes.habits("habits")) },
                    onNavigateToTasks = { navigateTopLevel(Routes.habits("tasks")) },
                    onNavigateToCalendar = { navigateTopLevel(Routes.CALENDAR) },
                    onNavigateToStatistics = { navigateTopLevel(Routes.STATISTICS) },
                    onAddHabit = { navigateTopLevel(Routes.habits("habits", create = true)) },
                    onAddTask = { navigateTopLevel(Routes.habits("tasks", create = true)) },
                    onOpenGuide = { navController.navigate(Routes.GUIDE) { launchSingleTop = true } },
                    onOpenAssistant = { navController.navigate(Routes.ASSISTANT) { launchSingleTop = true } }
                )
            }
            composable(
                route = Routes.HABITS,
                arguments = listOf(
                    navArgument("tab") {
                        type = NavType.StringType
                        defaultValue = "habits"
                        nullable = true
                    },
                    navArgument("create") {
                        type = NavType.BoolType
                        defaultValue = false
                    }
                )
            ) { entry ->
                val habitsVm: HabitsViewModel = viewModel(factory = factory)
                val tasksVm: TasksViewModel = viewModel(factory = factory)
                HabitsScreen(
                    initialTab = entry.arguments?.getString("tab"),
                    autoCreate = entry.arguments?.getBoolean("create") ?: false,
                    habitsViewModel = habitsVm,
                    tasksViewModel = tasksVm
                )
            }
            composable(Routes.CALENDAR) {
                val calendarVm: CalendarViewModel = viewModel(factory = factory)
                CalendarScreen(viewModel = calendarVm)
            }
            composable(Routes.STATISTICS) {
                val statsVm: StatisticsViewModel = viewModel(factory = factory)
                StatisticsScreen(viewModel = statsVm)
            }
            composable(Routes.SETTINGS) {
                val settingsVm: SettingsViewModel = viewModel(factory = factory)
                SettingsScreen(
                    viewModel = settingsVm,
                    onOpenGuide = { navController.navigate(Routes.GUIDE) { launchSingleTop = true } }
                )
            }
            composable(Routes.ASSISTANT) {
                val assistantVm: com.daygrid.app.ui.assistant.AssistantViewModel =
                    viewModel(factory = factory)
                com.daygrid.app.ui.assistant.AssistantScreen(
                    viewModel = assistantVm,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Routes.GUIDE) {
                com.daygrid.app.ui.guide.GuideScreen(
                    onNavigate = { route ->
                        navController.navigate(route) { launchSingleTop = true }
                    },
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

package dev.exedrak.cadence.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.exedrak.cadence.R
import dev.exedrak.cadence.core.designsystem.icon.CadenceIcons
import dev.exedrak.cadence.feature.activities.ActivitiesRoute
import dev.exedrak.cadence.feature.agenda.AgendaRoute
import dev.exedrak.cadence.feature.editor.ActivityEditorRoute
import dev.exedrak.cadence.feature.projects.ProjectDetailRoute
import dev.exedrak.cadence.feature.projects.ProjectEditorResult
import dev.exedrak.cadence.feature.projects.ProjectEditorRoute
import dev.exedrak.cadence.feature.projects.ProjectsRoute
import dev.exedrak.cadence.feature.settings.SettingsRoute
import dev.exedrak.cadence.feature.stats.StatsRoute
import dev.exedrak.cadence.feature.update.UpdateHost
import dev.exedrak.cadence.navigation.ActivitiesDestination
import dev.exedrak.cadence.navigation.ActivityEditorDestination
import dev.exedrak.cadence.navigation.AgendaDestination
import dev.exedrak.cadence.navigation.ProjectDetailDestination
import dev.exedrak.cadence.navigation.ProjectEditorDestination
import dev.exedrak.cadence.navigation.ProjectsDestination
import dev.exedrak.cadence.navigation.SettingsDestination
import dev.exedrak.cadence.navigation.StatsDestination
import kotlin.reflect.KClass

/** Destinations reachable from the bottom navigation bar. */
private enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
) {
    AGENDA(AgendaDestination, AgendaDestination::class, CadenceIcons.Today, R.string.nav_agenda),
    PROJECTS(ProjectsDestination, ProjectsDestination::class, CadenceIcons.Folder, R.string.nav_projects),
    ACTIVITIES(ActivitiesDestination, ActivitiesDestination::class, CadenceIcons.List, R.string.nav_activities),
    STATS(StatsDestination, StatsDestination::class, CadenceIcons.BarChart, R.string.nav_stats),
}

/** App shell: bottom navigation between top-level screens, full-screen editor on top. */
@Composable
fun CadenceApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { top -> currentDestination?.hasRoute(top.routeClass) == true }

    Scaffold(
        modifier = modifier,
        // Screens draw their own top bars and insets; this scaffold only reserves room for the bottom bar.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { top ->
                        NavigationBarItem(
                            selected = currentDestination?.hierarchy?.any { it.hasRoute(top.routeClass) } == true,
                            onClick = { navController.navigateToTopLevel(top) },
                            icon = { Icon(painterResource(top.icon), contentDescription = null) },
                            label = { Text(stringResource(top.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = AgendaDestination,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable<AgendaDestination> {
                AgendaRoute(
                    onCreateActivity = dropUnlessResumed { navController.navigate(ActivityEditorDestination()) },
                    onEditActivity = { id -> navController.navigate(ActivityEditorDestination(activityId = id.value)) },
                    onOpenProject = { id -> navController.navigate(ProjectDetailDestination(id.value)) },
                )
            }
            composable<ProjectsDestination> {
                ProjectsRoute(
                    onCreateProject = dropUnlessResumed { navController.navigate(ProjectEditorDestination()) },
                    onOpenProject = { id -> navController.navigate(ProjectDetailDestination(id.value)) },
                )
            }
            composable<ProjectDetailDestination> {
                ProjectDetailRoute(
                    onBack = dropUnlessResumed { navController.popBackStack() },
                    onEditProject = { id -> navController.navigate(ProjectEditorDestination(id.value)) },
                    onAddTask = { id -> navController.navigate(ActivityEditorDestination(projectId = id.value)) },
                    onEditTask = { id -> navController.navigate(ActivityEditorDestination(activityId = id.value)) },
                )
            }
            composable<ProjectEditorDestination> {
                ProjectEditorRoute(
                    onFinish = { result -> navController.afterProjectEdit(result) },
                    onClose = dropUnlessResumed { navController.popBackStack() },
                )
            }
            composable<ActivitiesDestination> {
                ActivitiesRoute(
                    onCreateActivity = dropUnlessResumed { navController.navigate(ActivityEditorDestination()) },
                    onOpenActivity = { id -> navController.navigate(ActivityEditorDestination(activityId = id.value)) },
                    onOpenSettings = dropUnlessResumed { navController.navigate(SettingsDestination) },
                )
            }
            composable<StatsDestination> { StatsRoute() }
            composable<SettingsDestination> {
                SettingsRoute(onBack = dropUnlessResumed { navController.popBackStack() })
            }
            composable<ActivityEditorDestination> {
                // dropUnlessResumed ignores a second close request while the exit transition runs.
                ActivityEditorRoute(onClose = dropUnlessResumed { navController.popBackStack() })
            }
        }
    }
    // Over every screen: the daily update check, and the dialog while an update downloads or installs.
    UpdateHost()
}

/** A new project opens right away; a deleted one takes its detail screen with it. */
private fun NavHostController.afterProjectEdit(result: ProjectEditorResult) {
    when (result) {
        is ProjectEditorResult.Created -> {
            navigate(ProjectDetailDestination(result.id.value)) {
                popUpTo<ProjectEditorDestination> { inclusive = true }
            }
        }

        ProjectEditorResult.Deleted -> {
            if (!popBackStack<ProjectDetailDestination>(inclusive = true)) popBackStack()
        }

        ProjectEditorResult.Saved, ProjectEditorResult.Missing -> {
            popBackStack()
        }
    }
}

/** Switches tabs keeping one copy of each tab on the back stack and restoring its state. */
private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

package dev.exedrak.cadence.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.exedrak.cadence.feature.activities.ActivitiesRoute
import dev.exedrak.cadence.feature.editor.ActivityEditorRoute
import dev.exedrak.cadence.navigation.ActivitiesDestination
import dev.exedrak.cadence.navigation.ActivityEditorDestination

/** App shell: owns navigation between feature screens. */
@Composable
fun CadenceApp(modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = ActivitiesDestination, modifier = modifier) {
        composable<ActivitiesDestination> {
            ActivitiesRoute(
                onCreateActivity = dropUnlessResumed { navController.navigate(ActivityEditorDestination()) },
                onOpenActivity = { id -> navController.navigate(ActivityEditorDestination(activityId = id.value)) },
            )
        }
        composable<ActivityEditorDestination> {
            // dropUnlessResumed ignores a second close request while the exit transition runs.
            ActivityEditorRoute(onClose = dropUnlessResumed { navController.popBackStack() })
        }
    }
}

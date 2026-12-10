package id.voca.audio.ui.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import id.voca.audio.R
import id.voca.audio.di.AppContainer
import id.voca.audio.ui.history.HistoryScreen
import id.voca.audio.ui.models.ModelManagerScreen
import id.voca.audio.ui.practice.PracticeHomeScreen
import id.voca.audio.ui.record.RecordStudioHomeScreen

object VocaRoutes {
    // Top-level tabs (2 Mode Utama + Riwayat + Model AI)
    const val PRACTICE_HOME = "practice_home"
    const val RECORD_STUDIO = "record_studio"
    const val HISTORY = "history"
    const val MODELS = "models"

    // Sub-routes Tahap 3
    const val PRACTICE_PROJECT_EDITOR = "practice_project_editor"
    const val PRACTICE_SESSION = "practice_session"
    const val PRACTICE_REVIEW = "practice_review"
    const val RECORD_SESSION_STUDIO = "record_session_studio"
}

private data class TopLevelDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(
        route = VocaRoutes.PRACTICE_HOME,
        labelRes = R.string.nav_practice,
        iconRes = R.drawable.ic_practice,
    ),
    TopLevelDestination(
        route = VocaRoutes.RECORD_STUDIO,
        labelRes = R.string.nav_record,
        iconRes = R.drawable.ic_mic,
    ),
    TopLevelDestination(
        route = VocaRoutes.HISTORY,
        labelRes = R.string.nav_history,
        iconRes = R.drawable.ic_history,
    ),
    TopLevelDestination(
        route = VocaRoutes.MODELS,
        labelRes = R.string.nav_models,
        iconRes = R.drawable.ic_tune,
    ),
)

@Composable
fun VocaNavGraph(
    container: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        bottomBar = {
            NavigationBar {
                topLevelDestinations.forEach { destination ->
                    val selected = currentDestination?.hierarchy?.any { it.route == destination.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                painter = painterResource(id = destination.iconRes),
                                contentDescription = stringResource(id = destination.labelRes),
                            )
                        },
                        label = {
                            Text(text = stringResource(id = destination.labelRes))
                        },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = VocaRoutes.PRACTICE_HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable(route = VocaRoutes.PRACTICE_HOME) {
                PracticeHomeScreen(
                    presetRepository = container.presetRepository,
                    projectRepository = container.projectRepository,
                )
            }
            composable(route = VocaRoutes.RECORD_STUDIO) {
                RecordStudioHomeScreen(
                    modelManager = container.modelManager,
                    onOpenModelManager = {
                        navController.navigate(VocaRoutes.MODELS) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
            composable(route = VocaRoutes.HISTORY) {
                HistoryScreen(
                    sessionRepository = container.sessionRepository,
                    audioFileManager = container.audioFileManager,
                )
            }
            composable(route = VocaRoutes.MODELS) {
                ModelManagerScreen(modelManager = container.modelManager)
            }
        }
    }
}

package com.android.voca.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.android.voca.ui.history.HistoryScreen
import com.android.voca.ui.home.HomeScreen
import com.android.voca.ui.practice.AnalyzingScreen
import com.android.voca.ui.practice.PracticeScreen
import com.android.voca.ui.review.ReviewScreen
import com.android.voca.ui.script.ScriptEditorScreen
import com.android.voca.ui.state.VocaAppState

object VocaRoutes {
    const val HOME = "home"
    const val SCRIPT_EDITOR = "script_editor"
    const val PRACTICE = "practice"
    const val ANALYZING = "analyzing"
    const val REVIEW = "review"
    const val HISTORY = "history"

    fun scriptEditor(scriptId: Long = 0L): String = "$SCRIPT_EDITOR?scriptId=$scriptId"
    fun practice(scriptId: Long): String = "$PRACTICE/$scriptId"
    fun review(sessionId: Long): String = "$REVIEW/$sessionId"
}

@Composable
fun VocaNavGraph(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    appState: VocaAppState = remember { VocaAppState() }
) {
    NavHost(
        navController = navController,
        startDestination = VocaRoutes.HOME,
        modifier = modifier
    ) {
        composable(route = VocaRoutes.HOME) {
            HomeScreen(
                appState = appState,
                onCreateProject = {
                    navController.navigate(VocaRoutes.scriptEditor())
                },
                onEditProject = { projectId ->
                    navController.navigate(VocaRoutes.scriptEditor(projectId))
                },
                onStartPractice = { projectId ->
                    navController.navigate(VocaRoutes.practice(projectId))
                },
                onOpenHistory = {
                    navController.navigate(VocaRoutes.HISTORY)
                }
            )
        }

        composable(
            route = "${VocaRoutes.SCRIPT_EDITOR}?scriptId={scriptId}",
            arguments = listOf(
                navArgument("scriptId") {
                    type = NavType.LongType
                    defaultValue = 0L
                }
            )
        ) { backStackEntry ->
            val scriptId = backStackEntry.arguments?.getLong("scriptId") ?: 0L
            ScriptEditorScreen(
                appState = appState,
                scriptId = if (scriptId > 0L) scriptId else null,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = "${VocaRoutes.PRACTICE}/{scriptId}",
            arguments = listOf(
                navArgument("scriptId") {
                    type = NavType.LongType
                }
            )
        ) { backStackEntry ->
            val scriptId = backStackEntry.arguments?.getLong("scriptId") ?: 0L
            PracticeScreen(
                appState = appState,
                scriptId = scriptId,
                onNavigateBack = { navController.popBackStack() },
                onFinishPractice = {
                    navController.navigate(VocaRoutes.ANALYZING) {
                        popUpTo(VocaRoutes.HOME)
                    }
                    appState.finishPracticeAndAnalyze { createdSessionId ->
                        navController.navigate(VocaRoutes.review(createdSessionId)) {
                            popUpTo(VocaRoutes.HOME)
                        }
                    }
                }
            )
        }

        composable(route = VocaRoutes.ANALYZING) {
            AnalyzingScreen(appState = appState)
        }

        composable(
            route = "${VocaRoutes.REVIEW}/{sessionId}",
            arguments = listOf(
                navArgument("sessionId") {
                    type = NavType.LongType
                }
            )
        ) { backStackEntry ->
            val sessionId = backStackEntry.arguments?.getLong("sessionId") ?: 0L
            ReviewScreen(
                appState = appState,
                sessionId = sessionId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(route = VocaRoutes.HISTORY) {
            HistoryScreen(
                appState = appState,
                onNavigateBack = { navController.popBackStack() },
                onOpenSession = { sessionId ->
                    navController.navigate(VocaRoutes.review(sessionId))
                }
            )
        }
    }
}

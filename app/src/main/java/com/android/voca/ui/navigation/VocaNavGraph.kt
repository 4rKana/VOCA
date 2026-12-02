package com.android.voca.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.android.voca.ui.home.HomeScreen

object VocaRoutes {
    const val HOME = "home"
    const val SCRIPT_EDITOR = "script_editor"
    const val PRACTICE = "practice"
    const val ANALYZING = "analyzing"
    const val REVIEW = "review"
    const val HISTORY = "history"
}

@Composable
fun VocaNavGraph(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = VocaRoutes.HOME,
        modifier = modifier
    ) {
        composable(route = VocaRoutes.HOME) {
            HomeScreen()
        }
    }
}

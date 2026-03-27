package com.jayden.hrvmorning.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.jayden.hrvmorning.ui.screens.DashboardScreen
import com.jayden.hrvmorning.ui.screens.HistoryScreen
import com.jayden.hrvmorning.ui.screens.MeasurementScreen
import com.jayden.hrvmorning.ui.screens.ResultsScreen
import com.jayden.hrvmorning.ui.screens.SettingsScreen

sealed class Screen(val route: String) {
    data object Dashboard : Screen("dashboard")
    data object Measurement : Screen("measurement")
    data object Results : Screen("results/{readingId}") {
        fun createRoute(readingId: Long) = "results/$readingId"
    }
    data object History : Screen("history")
    data object Settings : Screen("settings")
}

@Composable
fun NavGraph(
    navController: NavHostController,
    startDestination: String = Screen.Dashboard.route
) {
    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                onStartMeasurement = {
                    navController.navigate(Screen.Measurement.route)
                },
                onNavigateToHistory = {
                    navController.navigate(Screen.History.route)
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                }
            )
        }

        composable(Screen.Measurement.route) {
            MeasurementScreen(
                onMeasurementComplete = { readingId ->
                    navController.navigate(Screen.Results.createRoute(readingId)) {
                        popUpTo(Screen.Dashboard.route)
                    }
                },
                onCancel = {
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = Screen.Results.route,
            arguments = listOf(
                navArgument("readingId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val readingId = backStackEntry.arguments?.getLong("readingId") ?: 0L
            ResultsScreen(
                readingId = readingId,
                onDone = {
                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.Dashboard.route) { inclusive = true }
                    }
                }
            )
        }

        composable(Screen.History.route) {
            HistoryScreen(
                onNavigateBack = {
                    navController.popBackStack()
                },
                onReadingClick = { readingId ->
                    navController.navigate(Screen.Results.createRoute(readingId))
                }
            )
        }

        composable(Screen.Settings.route) {
            SettingsScreen(
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}

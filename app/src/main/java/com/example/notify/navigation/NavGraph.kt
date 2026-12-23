package com.example.notify.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.notify.screens.Settings.FAQsScreen
import com.example.notify.screens.Settings.GuideScreen
import com.example.notify.screens.Settings.SettingsScreen
import com.example.notify.screens.dashboard.MoreInfoScreen
import com.example.notify.screens.dashboard.SyncCalendarScreen

@Composable
fun Nav(
    navController: NavHostController = rememberNavController()
) {
    NavHost(navController = navController,
        startDestination = Screens.AuthRoute.route,
        enterTransition = {
            EnterTransition.None
        },
        exitTransition = {
            ExitTransition.None
        })
    {
        authGraph(navController)
        dashGraph(navController)
        groupGraph(navController)

        composable(Screens.ScreenSettingsRoute.route) {
            SettingsScreen(navController = navController)
        }
        composable(Screens.ScreenGuideRoute.route) {
            GuideScreen(navController = navController)
        }
        composable(Screens.ScreenFaqsRoute.route) {
            FAQsScreen(navController = navController)
        }
        composable(Screens.ScreenMoreInfoRoute.route) {
            MoreInfoScreen(navController = navController)
        }
        composable(Screens.ScreenSyncCalendarRoute.route) {
            SyncCalendarScreen(navController = navController)
        }
    }
}
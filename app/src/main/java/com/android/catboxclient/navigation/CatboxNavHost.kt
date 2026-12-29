package com.android.catboxclient.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.android.catboxclient.CatboxScreen
import com.android.catboxclient.SettingsScreen
import com.android.catboxclient.history.HistoryScreen
import kotlinx.serialization.Serializable

// 型別安全的路由
@Serializable
data object HomeRoute

@Serializable
data object HistoryRoute

@Serializable
data object SettingsRoute

@Composable
fun CatboxNavHost(
    sharedUris: List<Uri>,
    onSharedUrisConsumed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()

    LaunchedEffect(sharedUris) {
        val currentRoute = navController.currentDestination?.route
        if (sharedUris.isNotEmpty() && currentRoute != null && !currentRoute.endsWith("HomeRoute")) {
            navController.navigate(HomeRoute) {
                popUpTo(HomeRoute) { inclusive = false }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = HomeRoute,
        modifier = modifier
    ) {
        composable<HomeRoute> {
            CatboxScreen(
                sharedUris = sharedUris,
                onSharedUrisConsumed = onSharedUrisConsumed,
                onNavigateToHistory = {
                    navController.navigate(HistoryRoute) {
                        launchSingleTop = true
                    }
                },
                onNavigateToSettings = {
                    navController.navigate(SettingsRoute) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable<HistoryRoute> { entry ->
            HistoryScreen(onBack = { if (entry.isResumed) navController.popBackStack() })
        }
        composable<SettingsRoute> { entry ->
            SettingsScreen(
                onBack = { if (entry.isResumed) navController.popBackStack() }
            )
        }
    }
}

private val NavBackStackEntry.isResumed: Boolean
    get() = lifecycle.currentState == Lifecycle.State.RESUMED
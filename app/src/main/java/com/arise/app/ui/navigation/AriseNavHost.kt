package com.arise.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.arise.app.ui.home.HomeScreen
import com.arise.app.ui.focus.FocusScreen
import com.arise.app.ui.onboarding.PermissionOnboardingScreen
import com.arise.app.ui.more.MoreScreen
import com.arise.app.ui.train.TrainScreen
import com.arise.app.ui.wallet.WalletScreen

enum class AriseTab(
    val route: String,
    val label: String
) {
    HOME("home", "Home"),
    TRAIN("train", "Train"),
    FOCUS("focus", "Focus"),
    WALLET("wallet", "Wallet"),
    MORE("more", "More")
}

private const val ROUTE_ONBOARDING = "onboarding"

@Composable
fun AriseAppShell(
    startOnOnboarding: Boolean,
    pendingTabRoute: String?,
    onPendingTabConsumed: () -> Unit
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    LaunchedEffect(pendingTabRoute) {
        if (!pendingTabRoute.isNullOrBlank()) {
            val target = AriseTab.entries.firstOrNull { it.route == pendingTabRoute }
            if (target != null) {
                navController.navigate(target.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
            onPendingTabConsumed()
        }
    }

    val showBottomBar = currentRoute != ROUTE_ONBOARDING

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(tonalElevation = 0.dp) {
                    AriseTab.entries.forEach { tab ->
                        val selected = navBackStackEntry?.destination?.hierarchy?.any {
                            it.route == tab.route
                        } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Text(
                                    text = tab.label.take(1),
                                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (startOnOnboarding) ROUTE_ONBOARDING else AriseTab.HOME.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(ROUTE_ONBOARDING) {
                PermissionOnboardingScreen(
                    onFinished = {
                        navController.navigate(AriseTab.HOME.route) {
                            popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(AriseTab.HOME.route) {
                HomeScreen(
                    onOpenPermissions = {
                        navController.navigate(ROUTE_ONBOARDING)
                    },
                    onNavigateToTab = { targetTab ->
                        navController.navigate(targetTab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(AriseTab.TRAIN.route) {
                TrainScreen(
                    onOpenWallet = {
                        navController.navigate(AriseTab.WALLET.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
            composable(AriseTab.FOCUS.route) {
                FocusScreen()
            }
            composable(AriseTab.WALLET.route) {
                WalletScreen()
            }
            composable(AriseTab.MORE.route) {
                MoreScreen(
                    onOpenPermissions = {
                        navController.navigate(ROUTE_ONBOARDING)
                    },
                    onNavigateToTab = { targetTab ->
                        navController.navigate(targetTab.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    }
}

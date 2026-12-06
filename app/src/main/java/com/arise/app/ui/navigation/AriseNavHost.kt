package com.arise.app.ui.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.arise.app.BuildConfig
import com.arise.app.R
import com.arise.app.ui.animation.AnimationGalleryScreen
import com.arise.app.ui.home.HomeScreen
import com.arise.app.ui.focus.FocusScreen
import com.arise.app.ui.onboarding.PermissionOnboardingScreen
import com.arise.app.ui.more.MoreScreen
import com.arise.app.ui.phase7.AnalyticsScreen
import com.arise.app.ui.phase7.GoalsScreen
import com.arise.app.ui.phase7.ReflectionJournalScreen
import com.arise.app.ui.phase7.SleepRoutineScreen
import com.arise.app.ui.theme.AriseTheme
import com.arise.app.ui.train.TrainScreen
import com.arise.app.ui.wallet.WalletScreen

enum class AriseTab(
    val route: String,
    val label: String,
    @param:DrawableRes val iconRes: Int
) {
    HOME("home", "Home", R.drawable.ic_nav_home),
    TRAIN("train", "Train", R.drawable.ic_nav_train),
    FOCUS("focus", "Focus", R.drawable.ic_nav_focus),
    WALLET("wallet", "Wallet", R.drawable.ic_nav_wallet),
    MORE("more", "More", R.drawable.ic_nav_more)
}

private const val ROUTE_ONBOARDING = "onboarding"
private const val ROUTE_JOURNAL = "phase7/journal"
private const val ROUTE_SLEEP = "phase7/sleep"
private const val ROUTE_GOALS = "phase7/goals"
private const val ROUTE_ANALYTICS = "phase7/analytics"
private const val ROUTE_ANIMATION_GALLERY = "debug/animations"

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

    val topRoutes = remember { AriseTab.entries.map { it.route }.toSet() }
    val showBottomBar = currentRoute in topRoutes

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp
                ) {
                    val semantic = AriseTheme.colors
                    AriseTab.entries.forEach { tab ->
                        val selected = navBackStackEntry?.destination?.hierarchy?.any {
                            it.route == tab.route
                        } == true
                        val activeColor = when (tab) {
                            AriseTab.FOCUS -> semantic.focusBlue
                            else -> semantic.workoutLime
                        }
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
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = activeColor,
                                selectedTextColor = activeColor,
                                indicatorColor = activeColor.copy(alpha = 0.14f),
                                unselectedIconColor = semantic.inactiveGrey,
                                unselectedTextColor = semantic.inactiveGrey
                            ),
                            icon = {
                                Icon(
                                    painter = painterResource(id = tab.iconRes),
                                    contentDescription = tab.label,
                                    modifier = Modifier.size(22.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tab.label,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (startOnOnboarding) ROUTE_ONBOARDING else AriseTab.HOME.route,
            enterTransition = { fadeIn(animationSpec = tween(150)) },
            exitTransition = { fadeOut(animationSpec = tween(120)) },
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
                    },
                    onOpenJournal = { navController.navigate(ROUTE_JOURNAL) },
                    onOpenSleepRoutine = { navController.navigate(ROUTE_SLEEP) },
                    onOpenGoals = { navController.navigate(ROUTE_GOALS) },
                    onOpenAnalytics = { navController.navigate(ROUTE_ANALYTICS) }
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
                    },
                    onOpenJournal = { navController.navigate(ROUTE_JOURNAL) },
                    onOpenSleepRoutine = { navController.navigate(ROUTE_SLEEP) },
                    onOpenGoals = { navController.navigate(ROUTE_GOALS) },
                    onOpenAnalytics = { navController.navigate(ROUTE_ANALYTICS) },
                    onOpenAnimationGallery = { navController.navigate(ROUTE_ANIMATION_GALLERY) }
                )
            }
            composable(ROUTE_JOURNAL) {
                ReflectionJournalScreen(onBack = { navController.popBackStack() })
            }
            composable(ROUTE_SLEEP) {
                SleepRoutineScreen(onBack = { navController.popBackStack() })
            }
            composable(ROUTE_GOALS) {
                GoalsScreen(onBack = { navController.popBackStack() })
            }
            composable(ROUTE_ANALYTICS) {
                AnalyticsScreen(onBack = { navController.popBackStack() })
            }
            if (BuildConfig.DEBUG) {
                composable(ROUTE_ANIMATION_GALLERY) {
                    AnimationGalleryScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }
}

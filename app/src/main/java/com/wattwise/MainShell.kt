package com.wattwise

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Power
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.wattwise.designsystem.components.EnergyBackground
import com.wattwise.designsystem.motion.rememberReduceMotion
import com.wattwise.feature.appliances.AppliancesScreen
import com.wattwise.feature.dashboard.DashboardScreen
import com.wattwise.feature.energy.EnergyIntelligenceScreen
import com.wattwise.feature.energy.HistoryScreen
import com.wattwise.feature.profile.ProfileScreen
import com.wattwise.feature.profile.HouseholdSettingsScreen
import com.wattwise.feature.profile.TariffSettingsScreen
import com.wattwise.feature.settings.HelpScreen
import com.wattwise.feature.settings.NotificationCentreScreen

private const val HISTORY_ROUTE = "history"
private const val NOTIFICATIONS_ROUTE = "notifications"
private const val HOUSEHOLD_ROUTE = "household"
private const val TARIFF_ROUTE = "tariff"
private const val HELP_ROUTE = "help"

// The four tabs. Adding a tab later = adding one line here.
private enum class MainTab(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Rounded.Home),
    INSIGHTS("insights", "Insights", Icons.Rounded.Insights),
    APPLIANCES("appliances", "Appliances", Icons.Rounded.Power),
    PROFILE("profile", "Profile", Icons.Rounded.Person),
}

@Composable
fun MainShell(openNotifications: Boolean, onNotificationsOpened: () -> Unit) {
    val navController = rememberNavController()

    LaunchedEffect(openNotifications) {
        if (openNotifications) {
            navController.navigate(NOTIFICATIONS_ROUTE)
            onNotificationsOpened()
        }
    }
    val reduceMotion = rememberReduceMotion()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // The bottom bar belongs to the four main tabs. Drill-down screens (History) hide it.
    // currentRoute is null for a split second at start-up, so treat that as "show".
    val showBottomBar = currentRoute == null || MainTab.entries.any { it.route == currentRoute }

    // Tabs cross-fade (no sliding), the Material "fade through" for sibling screens.
    val enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(220, delayMillis = 90))
    val exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(90))

    // One place that knows how to switch tabs (used by the bottom bar AND the quick actions).
    fun goToTab(tab: MainTab) {
        navController.navigate(tab.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    EnergyBackground {
        Scaffold(
            containerColor = Color.Transparent,      // let our glowing background show through
            contentColor = MaterialTheme.colorScheme.onBackground,
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)) {
                        MainTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = currentRoute == tab.route,
                                onClick = { goToTab(tab) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                icon = { Icon(tab.icon, contentDescription = null) },   // the label already names it
                                label = { Text(tab.label) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = MainTab.HOME.route,
                modifier = Modifier.padding(innerPadding),
                enterTransition = { enter },
                exitTransition = { exit },
                popEnterTransition = { enter },
                popExitTransition = { exit },
            ) {
                composable(MainTab.HOME.route) {
                    DashboardScreen(
                        onOpenAppliances = { goToTab(MainTab.APPLIANCES) },
                        onOpenInsights = { goToTab(MainTab.INSIGHTS) },
                        onOpenHistory = { navController.navigate(HISTORY_ROUTE) },
                        onOpenNotifications = { navController.navigate(NOTIFICATIONS_ROUTE) },
                    )
                }
                composable(MainTab.INSIGHTS.route) { EnergyIntelligenceScreen() }
                composable(MainTab.APPLIANCES.route) { AppliancesScreen() }
                composable(HISTORY_ROUTE) { HistoryScreen(onBack = { navController.popBackStack() }) }
                composable(MainTab.PROFILE.route) {
                    ProfileScreen(
                        onOpenHousehold = { navController.navigate(HOUSEHOLD_ROUTE) },
                        onOpenTariff = { navController.navigate(TARIFF_ROUTE) },
                        onOpenHistory = { navController.navigate(HISTORY_ROUTE) },
                        onOpenAppliances = { goToTab(MainTab.APPLIANCES) },
                        onOpenNotifications = { navController.navigate(NOTIFICATIONS_ROUTE) },
                        onOpenHelp = { navController.navigate(HELP_ROUTE) },
                    )
                }
                composable(NOTIFICATIONS_ROUTE) {
                    NotificationCentreScreen(onBack = { navController.popBackStack() })
                }
                composable(HELP_ROUTE) { HelpScreen(onBack = { navController.popBackStack() }) }
                composable(HOUSEHOLD_ROUTE) { HouseholdSettingsScreen(onBack = { navController.popBackStack() }) }
                composable(TARIFF_ROUTE) { TariffSettingsScreen(onBack = { navController.popBackStack() }) }
            }
        }
    }
}


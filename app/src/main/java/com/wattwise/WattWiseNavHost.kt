package com.wattwise

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.compose.rememberNavController
import com.wattwise.designsystem.components.EnergyBackground
import com.wattwise.designsystem.motion.rememberReduceMotion
import com.wattwise.onboarding.SplashScreen
import com.wattwise.onboarding.WelcomeScreen
import com.wattwise.onboarding.setup.ConfigScreen
import com.wattwise.onboarding.setup.MeterTypeScreen
import com.wattwise.onboarding.setup.MunicipalityScreen
import com.wattwise.onboarding.setup.ProviderScreen
import com.wattwise.onboarding.setup.SetupViewModel
import com.wattwise.onboarding.SetupCompleteScreen
import com.wattwise.onboarding.setup.AppliancesScreen
import com.wattwise.onboarding.setup.HouseholdScreen

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val SETUP = "setup"                         // the nested graph itself
    const val SETUP_METER = "setup/meter"
    const val SETUP_MUNICIPALITY = "setup/municipality"
    const val SETUP_PROVIDER = "setup/provider"
    const val SETUP_CONFIG = "setup/config"
    const val SETUP_HOUSEHOLD = "setup/household"
    const val DASHBOARD = "dashboard"

    const val SETUP_APPLIANCES = "setup/appliances"
    const val COMPLETE = "complete"
}

// Gets the ONE SetupViewModel that belongs to the whole "setup" graph,
// so every setup screen reads and writes the same draft.
@Composable
private fun setupViewModel(navController: NavHostController, entry: NavBackStackEntry): SetupViewModel {
    val graphEntry = remember(entry) { navController.getBackStackEntry(Routes.SETUP) }
    return hiltViewModel(graphEntry)
}

@Composable
fun WattWiseNavHost(
    openNotifications: Boolean,
    onNotificationsOpened: () -> Unit,
    viewModel: AppViewModel = hiltViewModel(),
) {
    val navController = rememberNavController()
    val reduceMotion = rememberReduceMotion()

    val enter = if (reduceMotion) EnterTransition.None
    else fadeIn(tween(300, delayMillis = 90)) + scaleIn(tween(300, delayMillis = 90), initialScale = 0.92f)
    val exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(90))

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH,
        enterTransition = { enter },
        exitTransition = { exit },
        popEnterTransition = { enter },
        popExitTransition = { exit },
    ) {
        composable(Routes.SPLASH) {
            SplashScreen(onFinished = {
                val done = viewModel.onboardingComplete.value == true
                navController.navigate(if (done) Routes.DASHBOARD else Routes.WELCOME) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                }
            })
        }
        composable(Routes.WELCOME) {
            WelcomeScreen(onFinished = { navController.navigate(Routes.SETUP) })
        }

        // ---------- The setup journey: one graph, one shared draft ----------
        navigation(startDestination = Routes.SETUP_METER, route = Routes.SETUP) {
            composable(Routes.SETUP_METER) { entry ->
                MeterTypeScreen(
                    viewModel = setupViewModel(navController, entry),
                    onBack = { navController.popBackStack() },
                    onContinue = { navController.navigate(Routes.SETUP_MUNICIPALITY) },
                )
            }
            composable(Routes.SETUP_MUNICIPALITY) { entry ->
                MunicipalityScreen(
                    viewModel = setupViewModel(navController, entry),
                    onBack = { navController.popBackStack() },
                    onContinue = { navController.navigate(Routes.SETUP_PROVIDER) },
                )
            }
            composable(Routes.SETUP_PROVIDER) { entry ->
                ProviderScreen(
                    viewModel = setupViewModel(navController, entry),
                    onBack = { navController.popBackStack() },
                    onContinue = { navController.navigate(Routes.SETUP_CONFIG) },
                )
            }
            composable(Routes.SETUP_CONFIG) { entry ->
                ConfigScreen(
                    viewModel = setupViewModel(navController, entry),
                    onBack = { navController.popBackStack() },
                    onContinue = { navController.navigate(Routes.SETUP_HOUSEHOLD) },
                )
            }
            composable(Routes.SETUP_HOUSEHOLD) { entry ->
                HouseholdScreen(
                    viewModel = setupViewModel(navController, entry),
                    onBack = { navController.popBackStack() },
                    onContinue = { navController.navigate(Routes.SETUP_APPLIANCES) },
                )
            }
            composable(Routes.SETUP_APPLIANCES) { entry ->
                AppliancesScreen(
                    viewModel = setupViewModel(navController, entry),
                    onBack = { navController.popBackStack() },
                    onFinished = {
                        // Pop all setup and welcome destinations from the back stack.
                        navController.navigate(Routes.COMPLETE) {
                            popUpTo(Routes.WELCOME) { inclusive = true }
                        }
                    },
                )
            }
        }

        composable(Routes.COMPLETE) {
            SetupCompleteScreen(onFinished = {
                navController.navigate(Routes.DASHBOARD) {
                    popUpTo(Routes.COMPLETE) { inclusive = true }
                }
            })
        }
        composable(Routes.DASHBOARD) {
            MainShell(
                openNotifications = openNotifications,
                onNotificationsOpened = onNotificationsOpened,
            )
        }
    }
}

@Composable
private fun PlaceholderScreen(label: String) {
    EnergyBackground {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}
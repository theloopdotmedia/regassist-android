package com.theloop.regassist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.theloop.regassist.core.ui.theme.Motion
import com.theloop.regassist.core.ui.theme.RegiSureTheme
import com.theloop.regassist.feature.application.ui.ApplicationRoute
import com.theloop.regassist.feature.application.ui.ApplicationScreen
import com.theloop.regassist.feature.form.domain.ApplicationStatus
import com.theloop.regassist.feature.home.ui.HomeRoute
import com.theloop.regassist.feature.home.ui.HomeScreen
import com.theloop.regassist.feature.settings.ui.SettingsRoute
import com.theloop.regassist.feature.settings.ui.SettingsScreen
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RegiSureTheme {
                val navController = rememberNavController()
                NavHost(
                    navController = navController,
                    startDestination = HomeRoute,
                    enterTransition = { Motion.enter() },
                    exitTransition = { Motion.exit() },
                    popEnterTransition = { Motion.enter(forward = false) },
                    popExitTransition = { Motion.exit(forward = false) },
                ) {
                    composable<HomeRoute> {
                        HomeScreen(
                            onOpenApplication = {
                                // Straight to the form once the documents are in.
                                val startOnForm = it.status != ApplicationStatus.DocumentsPending
                                navController.navigate(ApplicationRoute(it.id, startOnForm = startOnForm))
                            },
                            onApplicationCreated = { navController.navigate(ApplicationRoute(it, isNew = true)) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                        )
                    }
                    composable<ApplicationRoute> { entry ->
                        val route = entry.toRoute<ApplicationRoute>()
                        ApplicationScreen(
                            isNew = route.isNew,
                            startOnForm = route.startOnForm,
                            onClose = { navController.popBackStack() },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                        )
                    }
                    composable<SettingsRoute> {
                        SettingsScreen(onClose = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}

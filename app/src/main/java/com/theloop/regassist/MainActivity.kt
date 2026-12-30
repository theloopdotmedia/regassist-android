package com.theloop.regassist

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.theloop.regassist.core.ui.theme.Motion
import com.theloop.regassist.core.ui.theme.RegiSureTheme
import com.theloop.regassist.feature.form.ui.FormRoute
import com.theloop.regassist.feature.form.ui.FormScreen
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
                            onOpenForm = { navController.navigate(FormRoute(it)) },
                            onNewForm = { navController.navigate(FormRoute()) },
                            onOpenSettings = { navController.navigate(SettingsRoute) },
                        )
                    }
                    composable<FormRoute> {
                        FormScreen(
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

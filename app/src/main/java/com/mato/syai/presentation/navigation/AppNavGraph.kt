package com.mato.syai.presentation.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.google.firebase.auth.FirebaseAuth
import com.mato.syai.splashScreen.ui.SplashScreen
import com.mato.syai.presentation.main.HomeScreen
import com.mato.syai.profile.LoginScreen
import com.mato.syai.presentation.settings.SettingsScreenPremium
import com.mato.syai.profile.ProfileScreen
import com.mato.syai.subscriptions.presentation.SubscriptionScreen

@Composable
fun AppNavGraph(navController: NavHostController) {

    val currentUser = FirebaseAuth.getInstance().currentUser
    NavHost(
        navController = navController,
        startDestination = "splash"
    ) {
        composable("splash") {
            SplashScreen(onSplashFinished = {
                if (currentUser != null) {
                    navController.navigate("home") {
                        popUpTo("splash") { inclusive = true }
                    }
                } else{
                    navController.navigate("login") {
                        popUpTo("splash") { inclusive = true }
                    }
                }

            })
        }
        composable("home") { HomeScreen(parentNavController = navController) }
        composable("login") { LoginScreen(navController) }

        composable("settings") { SettingsScreenPremium(navController) }

        composable("premium") {
            SubscriptionScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }
        composable("profile") {
            ProfileScreen(
                onBack = {
                    navController.popBackStack()
                }
            )
        }
        noteEditorGraph(navController)
    }
}

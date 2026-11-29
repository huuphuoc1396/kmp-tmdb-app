package com.banhmilabs.tmdb.cmp.composeApp

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.banhmilabs.tmdb.cmp.feature.favorites.ui.navigation.favoritesScreen
import com.banhmilabs.tmdb.cmp.feature.home.ui.navigation.HomeRoute
import com.banhmilabs.tmdb.cmp.feature.home.ui.navigation.homeScreen
import com.banhmilabs.tmdb.cmp.feature.onboarding.ui.navigation.OnboardingRoute
import com.banhmilabs.tmdb.cmp.feature.onboarding.ui.navigation.onboardingScreen
import com.banhmilabs.tmdb.cmp.feature.titledetails.ui.navigation.titleDetailsScreen

@Composable
internal fun AppNavHost(startRoute: Any, navController: NavHostController = rememberNavController()) {
    val navigate: (Any) -> Unit = { route -> navController.navigate(route) }
    NavHost(navController = navController, startDestination = startRoute) {
        onboardingScreen(
            onFinished = {
                navController.navigate(HomeRoute) { popUpTo<OnboardingRoute> { inclusive = true } }
            },
        )
        homeScreen(onNavigate = navigate)
        favoritesScreen(onBack = navController::navigateUp, onNavigate = navigate)
        titleDetailsScreen(onBack = navController::navigateUp, onNavigate = navigate)
    }
}

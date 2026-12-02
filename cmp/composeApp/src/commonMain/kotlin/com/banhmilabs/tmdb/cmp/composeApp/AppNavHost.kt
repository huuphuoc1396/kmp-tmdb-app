package com.banhmilabs.tmdb.cmp.composeApp

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import com.banhmilabs.tmdb.cmp.feature.favorites.impl.navigation.favoritesScreen
import com.banhmilabs.tmdb.cmp.feature.home.impl.navigation.HomeRoute
import com.banhmilabs.tmdb.cmp.feature.home.impl.navigation.homeScreen
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.navigation.OnboardingRoute
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.navigation.onboardingScreen
import com.banhmilabs.tmdb.cmp.feature.titledetails.impl.navigation.titleDetailsScreen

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

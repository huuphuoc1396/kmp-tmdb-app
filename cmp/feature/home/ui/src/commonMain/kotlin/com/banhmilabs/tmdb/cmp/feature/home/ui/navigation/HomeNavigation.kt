package com.banhmilabs.tmdb.cmp.feature.home.ui.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.banhmilabs.tmdb.cmp.feature.home.ui.HomeScreen

fun NavGraphBuilder.homeScreen(onNavigate: (Any) -> Unit) {
    composable<HomeRoute> { HomeScreen(onNavigate = onNavigate) }
}

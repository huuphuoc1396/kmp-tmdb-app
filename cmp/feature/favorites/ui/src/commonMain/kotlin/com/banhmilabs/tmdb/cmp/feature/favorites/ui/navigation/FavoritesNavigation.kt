package com.banhmilabs.tmdb.cmp.feature.favorites.ui.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.banhmilabs.tmdb.cmp.feature.favorites.nav.FavoritesRoute
import com.banhmilabs.tmdb.cmp.feature.favorites.ui.FavoritesScreen

fun NavGraphBuilder.favoritesScreen(onBack: () -> Unit, onNavigate: (Any) -> Unit) {
    composable<FavoritesRoute> { FavoritesScreen(onBack = onBack, onNavigate = onNavigate) }
}

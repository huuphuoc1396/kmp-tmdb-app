package com.banhmilabs.tmdb.cmp.feature.favorites.impl.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.banhmilabs.tmdb.cmp.feature.favorites.api.FavoritesRoute
import com.banhmilabs.tmdb.cmp.feature.favorites.impl.FavoritesScreen

fun NavGraphBuilder.favoritesScreen(onBack: () -> Unit, onNavigate: (Any) -> Unit) {
    composable<FavoritesRoute> { FavoritesScreen(onBack = onBack, onNavigate = onNavigate) }
}

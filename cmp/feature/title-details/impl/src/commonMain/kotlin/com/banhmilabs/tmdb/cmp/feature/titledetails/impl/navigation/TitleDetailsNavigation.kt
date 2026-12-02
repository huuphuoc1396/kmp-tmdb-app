package com.banhmilabs.tmdb.cmp.feature.titledetails.impl.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.banhmilabs.tmdb.cmp.feature.titledetails.api.TitleDetailsRoute
import com.banhmilabs.tmdb.cmp.feature.titledetails.impl.TitleDetailsScreen

fun NavGraphBuilder.titleDetailsScreen(onBack: () -> Unit, onNavigate: (Any) -> Unit) {
    composable<TitleDetailsRoute> { entry ->
        TitleDetailsScreen(
            titleId = entry.toRoute<TitleDetailsRoute>().titleId,
            onBack = onBack,
            onNavigate = onNavigate,
        )
    }
}

package com.banhmilabs.tmdb.cmp.feature.titledetails.ui.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.banhmilabs.tmdb.cmp.feature.titledetails.nav.TitleDetailsRoute
import com.banhmilabs.tmdb.cmp.feature.titledetails.ui.TitleDetailsScreen

fun NavGraphBuilder.titleDetailsScreen(onBack: () -> Unit, onNavigate: (Any) -> Unit) {
    composable<TitleDetailsRoute> { entry ->
        TitleDetailsScreen(
            titleId = entry.toRoute<TitleDetailsRoute>().titleId,
            onBack = onBack,
            onNavigate = onNavigate,
        )
    }
}

package com.banhmilabs.tmdb.cmp.feature.favorites.api

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

interface FavoritesSectionEntry {
    @Composable
    fun Section(onNavigate: (Any) -> Unit, modifier: Modifier)
}

package com.banhmilabs.tmdb.cmp.feature.favorites.impl.section

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.banhmilabs.tmdb.cmp.feature.favorites.api.FavoritesSectionEntry

internal class DefaultFavoritesSectionEntry : FavoritesSectionEntry {
    @Composable
    override fun Section(onNavigate: (Any) -> Unit, modifier: Modifier) {
        FavoritesSection(onNavigate = onNavigate, modifier = modifier)
    }
}

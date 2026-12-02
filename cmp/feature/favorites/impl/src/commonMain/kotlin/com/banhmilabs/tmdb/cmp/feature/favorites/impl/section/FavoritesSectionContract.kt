package com.banhmilabs.tmdb.cmp.feature.favorites.impl.section

import com.banhmilabs.tmdb.core.model.Language
import com.banhmilabs.tmdb.core.model.TitleId
import com.banhmilabs.tmdb.service.title.domain.FavoriteTitle

internal data class FavoritesSectionUiState(
    val favorites: List<FavoriteTitle> = emptyList(),
    val count: Int = 0,
    val pendingRemoval: FavoriteTitle? = null,
)

internal sealed interface FavoritesSectionIntent {
    data class LanguageChanged(val language: Language) : FavoritesSectionIntent

    data class TitleClicked(val id: TitleId) : FavoritesSectionIntent

    data object SeeAllClicked : FavoritesSectionIntent

    data class RemoveFavoriteClicked(val favorite: FavoriteTitle) : FavoritesSectionIntent

    data object RemoveFavoriteConfirmed : FavoritesSectionIntent

    data object RemoveFavoriteDismissed : FavoritesSectionIntent
}

internal sealed interface FavoritesSectionEffect {
    data class Navigate(val route: Any) : FavoritesSectionEffect
}

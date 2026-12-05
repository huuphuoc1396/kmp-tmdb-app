package com.banhmilabs.tmdb.cmp.feature.favorites.impl.section

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.banhmilabs.tmdb.cmp.feature.favorites.api.FavoritesRoute
import com.banhmilabs.tmdb.cmp.feature.titledetails.api.toDetailsRoute
import com.banhmilabs.tmdb.core.model.Language
import com.banhmilabs.tmdb.service.favorites.domain.FavoritesRepository
import com.banhmilabs.tmdb.service.title.domain.FavoriteTitle
import com.banhmilabs.tmdb.service.title.domain.ObserveFavoriteTitles
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val STOP_TIMEOUT_MILLIS = 5_000L
internal const val FAVORITES_SECTION_LIMIT = 10

@OptIn(ExperimentalCoroutinesApi::class)
internal class FavoritesSectionViewModel(
    observeFavoriteTitles: ObserveFavoriteTitles,
    private val favoritesRepository: FavoritesRepository,
) : ViewModel() {
    private val language = MutableStateFlow<Language?>(null)
    private val pendingRemoval = MutableStateFlow<FavoriteTitle?>(null)

    val state: StateFlow<FavoritesSectionUiState> = language
        .filterNotNull()
        .flatMapLatest { observeFavoriteTitles(it) }
        .combine(pendingRemoval) { all, pending ->
            FavoritesSectionUiState(
                favorites = all.take(FAVORITES_SECTION_LIMIT),
                count = all.size,
                pendingRemoval = pending,
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), FavoritesSectionUiState())

    private val _effects = Channel<FavoritesSectionEffect>(Channel.BUFFERED)
    val effects: Flow<FavoritesSectionEffect> = _effects.receiveAsFlow()

    fun onIntent(intent: FavoritesSectionIntent) {
        when (intent) {
            is FavoritesSectionIntent.LanguageChanged -> language.value = intent.language
            is FavoritesSectionIntent.TitleClicked -> navigate(intent.id.toDetailsRoute())
            FavoritesSectionIntent.SeeAllClicked -> navigate(FavoritesRoute)
            is FavoritesSectionIntent.RemoveFavoriteClicked -> pendingRemoval.compareAndSet(null, intent.favorite)
            FavoritesSectionIntent.RemoveFavoriteConfirmed -> confirmRemoval()
            FavoritesSectionIntent.RemoveFavoriteDismissed -> pendingRemoval.value = null
        }
    }

    private fun navigate(route: Any) {
        viewModelScope.launch { _effects.send(FavoritesSectionEffect.Navigate(route)) }
    }

    private fun confirmRemoval() {
        val favorite = pendingRemoval.getAndUpdate { null } ?: return
        viewModelScope.launch { favoritesRepository.setFavorite(favorite.id, isFavorite = false) }
    }
}

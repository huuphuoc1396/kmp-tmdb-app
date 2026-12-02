package com.banhmilabs.tmdb.cmp.feature.favorites.impl.section

import app.cash.turbine.test
import com.banhmilabs.tmdb.cmp.feature.favorites.api.FavoritesRoute
import com.banhmilabs.tmdb.cmp.feature.titledetails.api.TitleDetailsRoute
import com.banhmilabs.tmdb.core.model.Language
import com.banhmilabs.tmdb.core.model.TitleId
import com.banhmilabs.tmdb.core.model.TitleType
import com.banhmilabs.tmdb.core.testing.MainDispatcherTest
import com.banhmilabs.tmdb.service.favorites.fake.FakeFavoritesRepository
import com.banhmilabs.tmdb.service.title.domain.ObserveFavoriteTitles
import com.banhmilabs.tmdb.service.title.fake.FakeTitleDetailsRepository
import com.banhmilabs.tmdb.service.title.fake.TitleDetailsRepositoryContract.Companion.CONTRACT_MOVIE_DETAILS
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class FavoritesSectionViewModelTest : MainDispatcherTest() {
    private val favorites = FakeFavoritesRepository()
    private val details = FakeTitleDetailsRepository()
    private val viewModel by lazy { FavoritesSectionViewModel(ObserveFavoriteTitles(favorites, details), favorites) }

    @Test
    fun noFavoritesGivesEmptySection() = runTest(testDispatcher) {
        start()

        assertEquals(emptyList(), viewModel.state.value.favorites)
        assertEquals(0, viewModel.state.value.count)
    }

    @Test
    fun showsTenNewestFavoritesWithTotalCount() = runTest(testDispatcher) {
        val ids = (1L..12L).map { TitleId(it, TitleType.MOVIE) }
        ids.forEach { favorites.setFavorite(it, isFavorite = true) }

        start()

        assertEquals(ids.reversed().take(FAVORITES_SECTION_LIMIT), viewModel.state.value.favorites.map { it.id })
        assertEquals(12, viewModel.state.value.count)
    }

    @Test
    fun favoritesUpdateWhenOneIsAddedOrRemoved() = runTest(testDispatcher) {
        start()

        favorites.setFavorite(MOVIE, isFavorite = true)
        assertEquals(listOf(MOVIE), viewModel.state.value.favorites.map { it.id })

        favorites.setFavorite(MOVIE, isFavorite = false)
        assertEquals(0, viewModel.state.value.count)
    }

    @Test
    fun favoritesFollowLanguageChange() = runTest(testDispatcher) {
        details.setRemoteDetails(MOVIE, CONTRACT_MOVIE_DETAILS.copy(name = "Clube da Luta"))
        details.refresh(MOVIE, Language.PT_BR)
        details.setRemoteDetails(MOVIE, CONTRACT_MOVIE_DETAILS)
        details.refresh(MOVIE, Language.EN_US)
        favorites.setFavorite(MOVIE, isFavorite = true)

        start(Language.PT_BR)
        assertEquals("Clube da Luta", viewModel.state.value.favorites.single().summary?.name)

        viewModel.onIntent(FavoritesSectionIntent.LanguageChanged(Language.EN_US))
        assertEquals("Fight Club", viewModel.state.value.favorites.single().summary?.name)
    }

    @Test
    fun favoriteClickNavigatesToItsDetails() = runTest(testDispatcher) {
        viewModel.effects.test {
            viewModel.onIntent(FavoritesSectionIntent.TitleClicked(MOVIE))

            assertEquals(FavoritesSectionEffect.Navigate(TitleDetailsRoute(MOVIE.tmdbId, "MOVIE")), awaitItem())
        }
    }

    @Test
    fun seeAllNavigatesToFavorites() = runTest(testDispatcher) {
        viewModel.effects.test {
            viewModel.onIntent(FavoritesSectionIntent.SeeAllClicked)

            assertEquals(FavoritesSectionEffect.Navigate(FavoritesRoute), awaitItem())
        }
    }

    private fun TestScope.start(language: Language = Language.EN_US) {
        backgroundScope.launch { viewModel.state.collect {} }
        viewModel.onIntent(FavoritesSectionIntent.LanguageChanged(language))
    }

    private companion object {
        val MOVIE = CONTRACT_MOVIE_DETAILS.id
    }
}

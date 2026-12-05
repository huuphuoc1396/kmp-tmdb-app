package com.banhmilabs.tmdb.cmp.feature.favorites.impl.section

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
import kotlin.test.assertNull

class FavoritesSectionViewModelRemoveTest : MainDispatcherTest() {
    private val favorites = FakeFavoritesRepository()
    private val details = FakeTitleDetailsRepository()
    private val viewModel by lazy { FavoritesSectionViewModel(ObserveFavoriteTitles(favorites, details), favorites) }

    @Test
    fun removeClickAsksToConfirm() = runTest(testDispatcher) {
        favorites.setFavorite(MOVIE, isFavorite = true)
        start()
        val favorite = viewModel.state.value.favorites.single()

        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteClicked(favorite))

        assertEquals(favorite, viewModel.state.value.pendingRemoval)
        assertEquals(1, viewModel.state.value.count)
    }

    @Test
    fun secondRemoveClickKeepsFirstRequest() = runTest(testDispatcher) {
        favorites.setFavorite(MOVIE, isFavorite = true)
        favorites.setFavorite(SERIES, isFavorite = true)
        start()
        val (series, movie) = viewModel.state.value.favorites

        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteClicked(series))
        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteClicked(movie))

        assertEquals(series, viewModel.state.value.pendingRemoval)
    }

    @Test
    fun confirmRemovesFavoriteAndCloses() = runTest(testDispatcher) {
        favorites.setFavorite(MOVIE, isFavorite = true)
        favorites.setFavorite(SERIES, isFavorite = true)
        start()
        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteClicked(viewModel.state.value.favorites.first()))

        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteConfirmed)

        assertNull(viewModel.state.value.pendingRemoval)
        assertEquals(listOf(MOVIE), viewModel.state.value.favorites.map { it.id })
        assertEquals(1, viewModel.state.value.count)
    }

    @Test
    fun confirmTwiceWritesOnce() = runTest(testDispatcher) {
        favorites.setFavorite(MOVIE, isFavorite = true)
        start()
        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteClicked(viewModel.state.value.favorites.single()))

        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteConfirmed)
        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteConfirmed)

        assertEquals(listOf(MOVIE to true, MOVIE to false), favorites.writes)
    }

    @Test
    fun dismissKeepsFavorite() = runTest(testDispatcher) {
        favorites.setFavorite(MOVIE, isFavorite = true)
        start()
        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteClicked(viewModel.state.value.favorites.single()))

        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteDismissed)

        assertNull(viewModel.state.value.pendingRemoval)
        assertEquals(listOf(MOVIE), viewModel.state.value.favorites.map { it.id })
        assertEquals(listOf(MOVIE to true), favorites.writes)
    }

    @Test
    fun removingLastFavoriteHidesSection() = runTest(testDispatcher) {
        favorites.setFavorite(MOVIE, isFavorite = true)
        start()
        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteClicked(viewModel.state.value.favorites.single()))

        viewModel.onIntent(FavoritesSectionIntent.RemoveFavoriteConfirmed)

        assertEquals(0, viewModel.state.value.count)
        assertEquals(emptyList(), viewModel.state.value.favorites)
    }

    private fun TestScope.start(language: Language = Language.EN_US) {
        backgroundScope.launch { viewModel.state.collect {} }
        viewModel.onIntent(FavoritesSectionIntent.LanguageChanged(language))
    }

    private companion object {
        val MOVIE = CONTRACT_MOVIE_DETAILS.id
        val SERIES = TitleId(1399, TitleType.TV)
    }
}

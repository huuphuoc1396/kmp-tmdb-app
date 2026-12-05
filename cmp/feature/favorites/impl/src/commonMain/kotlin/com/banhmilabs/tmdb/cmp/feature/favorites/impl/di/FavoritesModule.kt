package com.banhmilabs.tmdb.cmp.feature.favorites.impl.di

import com.banhmilabs.tmdb.cmp.feature.favorites.api.FavoritesSectionEntry
import com.banhmilabs.tmdb.cmp.feature.favorites.impl.FavoritesViewModel
import com.banhmilabs.tmdb.cmp.feature.favorites.impl.section.DefaultFavoritesSectionEntry
import com.banhmilabs.tmdb.cmp.feature.favorites.impl.section.FavoritesSectionViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val favoritesModule = module {
    viewModelOf(::FavoritesViewModel)
    viewModelOf(::FavoritesSectionViewModel)
    single<FavoritesSectionEntry> { DefaultFavoritesSectionEntry() }
}

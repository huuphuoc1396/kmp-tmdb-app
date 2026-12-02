package com.banhmilabs.tmdb.cmp.feature.favorites.impl.di

import com.banhmilabs.tmdb.cmp.feature.favorites.impl.FavoritesViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val favoritesModule = module {
    viewModelOf(::FavoritesViewModel)
}

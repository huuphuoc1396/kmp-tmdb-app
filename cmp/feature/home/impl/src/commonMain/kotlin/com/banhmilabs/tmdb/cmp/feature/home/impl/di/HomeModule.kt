package com.banhmilabs.tmdb.cmp.feature.home.impl.di

import com.banhmilabs.tmdb.cmp.feature.home.impl.HomeViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val homeModule = module {
    viewModelOf(::HomeViewModel)
}

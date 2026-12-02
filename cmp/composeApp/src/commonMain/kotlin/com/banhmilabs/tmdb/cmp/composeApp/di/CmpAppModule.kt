package com.banhmilabs.tmdb.cmp.composeApp.di

import com.banhmilabs.tmdb.cmp.composeApp.AppViewModel
import com.banhmilabs.tmdb.cmp.feature.favorites.impl.di.favoritesModule
import com.banhmilabs.tmdb.cmp.feature.home.impl.di.homeModule
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.di.onboardingModule
import com.banhmilabs.tmdb.cmp.feature.titledetails.impl.di.titleDetailsModule
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val cmpAppModule = module {
    includes(onboardingModule, homeModule, favoritesModule, titleDetailsModule)
    viewModelOf(::AppViewModel)
}

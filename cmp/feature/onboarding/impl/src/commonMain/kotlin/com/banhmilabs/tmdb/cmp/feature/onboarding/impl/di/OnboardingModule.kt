package com.banhmilabs.tmdb.cmp.feature.onboarding.impl.di

import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.OnboardingViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val onboardingModule = module {
    viewModelOf(::OnboardingViewModel)
}

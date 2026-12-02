package com.banhmilabs.tmdb.cmp.feature.onboarding.impl

internal data class OnboardingUiState(val isNavigating: Boolean = false)

internal sealed interface OnboardingIntent {
    data object GetStartedClicked : OnboardingIntent
}

internal sealed interface OnboardingEffect {
    data object NavigateToHome : OnboardingEffect
}

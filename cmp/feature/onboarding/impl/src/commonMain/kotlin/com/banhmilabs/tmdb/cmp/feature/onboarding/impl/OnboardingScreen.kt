package com.banhmilabs.tmdb.cmp.feature.onboarding.impl

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.banhmilabs.tmdb.cmp.designsystem.TmdbSpacing
import com.banhmilabs.tmdb.cmp.designsystem.preview.TmdbPreview
import com.banhmilabs.tmdb.cmp.designsystem.preview.TmdbPreviews
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.component.GetStartedButton
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.generated.resources.Res
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.generated.resources.onboarding_artwork_placeholder
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.generated.resources.onboarding_body
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.generated.resources.onboarding_headline
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.generated.resources.onboarding_scrim
import com.banhmilabs.tmdb.cmp.feature.onboarding.impl.generated.resources.tmdb_logo
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

internal const val LOGO_TAG = "onboarding_logo"
internal const val CONTENT_TAG = "onboarding_content"

@Composable
internal fun OnboardingScreen(onFinished: () -> Unit, viewModel: OnboardingViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                OnboardingEffect.NavigateToHome -> onFinished()
            }
        }
    }
    OnboardingContent(state = state, onIntent = viewModel::onIntent)
}

@Composable
internal fun OnboardingContent(
    state: OnboardingUiState,
    onIntent: (OnboardingIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Image(
            painter = painterResource(Res.drawable.onboarding_artwork_placeholder),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            alignment = Alignment.TopCenter,
            contentScale = ContentScale.Crop,
        )
        Image(
            painter = painterResource(Res.drawable.onboarding_scrim),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillBounds,
        )
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = TmdbSpacing.xxl, end = TmdbSpacing.xxl, bottom = TmdbSpacing.xxl),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 320.dp).fillMaxWidth().testTag(CONTENT_TAG),
                    verticalArrangement = Arrangement.spacedBy(TmdbSpacing.lg),
                ) {
                    Image(
                        painter = painterResource(Res.drawable.tmdb_logo),
                        contentDescription = null,
                        modifier = Modifier.testTag(LOGO_TAG),
                    )
                    Text(
                        text = stringResource(Res.string.onboarding_headline),
                        modifier = Modifier.semantics { heading() },
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Light),
                    )
                    Text(
                        text = stringResource(Res.string.onboarding_body),
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    GetStartedButton(
                        enabled = !state.isNavigating,
                        onClick = { onIntent(OnboardingIntent.GetStartedClicked) },
                    )
                }
            }
        }
    }
}

@TmdbPreviews
@Composable
private fun OnboardingContentPreview() {
    TmdbPreview {
        OnboardingContent(state = OnboardingUiState(), onIntent = {})
    }
}

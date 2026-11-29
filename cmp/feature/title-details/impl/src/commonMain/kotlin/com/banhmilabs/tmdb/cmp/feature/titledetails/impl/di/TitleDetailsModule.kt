package com.banhmilabs.tmdb.cmp.feature.titledetails.impl.di

import com.banhmilabs.tmdb.cmp.feature.titledetails.impl.TitleDetailsViewModel
import com.banhmilabs.tmdb.core.model.TitleId
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val titleDetailsModule = module {
    viewModel { (titleId: TitleId) ->
        TitleDetailsViewModel(titleId = titleId, repository = get(), favorites = get())
    }
}

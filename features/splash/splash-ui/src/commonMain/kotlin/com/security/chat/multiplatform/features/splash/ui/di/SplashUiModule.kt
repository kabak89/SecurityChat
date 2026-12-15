package com.security.chat.multiplatform.features.splash.ui.di

import com.security.chat.multiplatform.features.splash.ui.screens.splash.SplashViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.ScopeDSL

public fun ScopeDSL.splashUiModule() {
    viewModelOf(::SplashViewModel)
}

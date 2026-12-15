package com.security.chat.multiplatform.features.onboarding.ui.di

import com.security.chat.multiplatform.features.onboarding.ui.screens.notificationpermission.NotificationPermissionViewModel
import com.security.chat.multiplatform.features.onboarding.ui.screens.welcome.WelcomeViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.ScopeDSL

public fun ScopeDSL.onboardingUiModule() {
    viewModelOf(::NotificationPermissionViewModel)
    viewModelOf(::WelcomeViewModel)
}

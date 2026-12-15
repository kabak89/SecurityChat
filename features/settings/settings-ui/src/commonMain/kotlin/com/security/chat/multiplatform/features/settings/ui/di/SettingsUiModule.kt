package com.security.chat.multiplatform.features.settings.ui.di

import com.security.chat.multiplatform.features.settings.ui.screens.main.SettingsMainViewModel
import com.security.chat.multiplatform.features.settings.ui.screens.notifications.NotificationsViewModel
import com.security.chat.multiplatform.features.settings.ui.screens.theme.ThemeViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.ScopeDSL

public fun ScopeDSL.settingsUiModule() {
    viewModelOf(::SettingsMainViewModel)
    viewModelOf(::ThemeViewModel)
    viewModelOf(::NotificationsViewModel)
}

package com.security.chat.multiplatform.features.profile.ui.di

import com.security.chat.multiplatform.features.profile.ui.screens.deleteprofile.DeleteProfileViewModel
import com.security.chat.multiplatform.features.profile.ui.screens.main.ProfileMainViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.ScopeDSL

public fun ScopeDSL.profileUiModule() {
    viewModelOf(::ProfileMainViewModel)
    viewModelOf(::DeleteProfileViewModel)
}

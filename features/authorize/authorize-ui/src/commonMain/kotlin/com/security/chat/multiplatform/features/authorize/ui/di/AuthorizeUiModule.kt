package com.security.chat.multiplatform.features.authorize.ui.di

import com.security.chat.multiplatform.features.authorize.ui.screens.authorize.AuthorizeViewModel
import com.security.chat.multiplatform.features.authorize.ui.screens.signin.SignInViewModel
import com.security.chat.multiplatform.features.authorize.ui.screens.signup.SignUpViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.ScopeDSL

public fun ScopeDSL.authorizeUiModule() {
    viewModelOf(::SignUpViewModel)
    viewModelOf(::SignInViewModel)
    viewModelOf(::AuthorizeViewModel)
}

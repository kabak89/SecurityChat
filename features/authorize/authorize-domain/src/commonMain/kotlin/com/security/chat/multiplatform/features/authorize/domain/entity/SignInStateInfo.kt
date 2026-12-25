package com.security.chat.multiplatform.features.authorize.domain.entity

public value class SignInStateInfo(
    val privateKey: String,
    val isSignInEnabled: Boolean,
    val isOnboardingPassed: Boolean,
)

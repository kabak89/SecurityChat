package com.security.chat.multiplatform.features.onboarding.domain.di

import com.security.chat.multiplatform.features.onboarding.domain.OnboardingModel
import com.security.chat.multiplatform.features.onboarding.domain.OnboardingModelImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.onboardingDomainModule() {
    scopedOf(::OnboardingModelImpl) bind OnboardingModel::class
}

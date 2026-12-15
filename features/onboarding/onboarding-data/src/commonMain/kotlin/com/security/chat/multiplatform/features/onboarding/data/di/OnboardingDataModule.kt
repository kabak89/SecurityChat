package com.security.chat.multiplatform.features.onboarding.data.di

import com.security.chat.multiplatform.features.onboarding.data.OnboardingRepoImpl
import com.security.chat.multiplatform.features.onboarding.domain.repo.OnboardingRepo
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.onboardingDataModule() {
    scopedOf(::OnboardingRepoImpl) bind OnboardingRepo::class
}

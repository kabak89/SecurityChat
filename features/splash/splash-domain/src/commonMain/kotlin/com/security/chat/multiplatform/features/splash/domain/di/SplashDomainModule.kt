package com.security.chat.multiplatform.features.splash.domain.di

import com.security.chat.multiplatform.features.splash.domain.SplashModel
import com.security.chat.multiplatform.features.splash.domain.SplashModelImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.splashDomainModule() {
    scopedOf(::SplashModelImpl) bind SplashModel::class
}

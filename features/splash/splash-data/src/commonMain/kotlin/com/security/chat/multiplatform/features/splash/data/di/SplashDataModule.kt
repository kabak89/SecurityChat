package com.security.chat.multiplatform.features.splash.data.di

import com.security.chat.multiplatform.features.splash.data.repoimpl.SplashRepoImpl
import com.security.chat.multiplatform.features.splash.domain.repo.SplashRepo
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.splashDataModule() {
    scopedOf(::SplashRepoImpl) bind SplashRepo::class
}

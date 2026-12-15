package com.security.chat.multiplatform.features.profile.data.di

import com.security.chat.multiplatform.features.profile.data.ProfileRepoImpl
import com.security.chat.multiplatform.features.profile.domain.repo.ProfileRepo
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.profileDataModule() {
    scopedOf(::ProfileRepoImpl) bind ProfileRepo::class
}

package com.security.chat.multiplatform.features.profile.domain.di

import com.security.chat.multiplatform.features.profile.domain.DeleteProfileModel
import com.security.chat.multiplatform.features.profile.domain.DeleteProfileModelImpl
import com.security.chat.multiplatform.features.profile.domain.ProfileModel
import com.security.chat.multiplatform.features.profile.domain.ProfileModelImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.profileDomainModule() {
    scopedOf(::ProfileModelImpl) bind ProfileModel::class
    scopedOf(::DeleteProfileModelImpl) bind DeleteProfileModel::class
}

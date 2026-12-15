package com.security.chat.multiplatform.features.authorize.data.di

import com.security.chat.multiplatform.features.authorize.data.repoimpl.SignInRepoImpl
import com.security.chat.multiplatform.features.authorize.data.repoimpl.SignUpRepoImpl
import com.security.chat.multiplatform.features.authorize.domain.repo.SignInRepo
import com.security.chat.multiplatform.features.authorize.domain.repo.SignUpRepo
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.authorizeDataModule() {
    scopedOf(::SignInRepoImpl) bind SignInRepo::class
    scopedOf(::SignUpRepoImpl) bind SignUpRepo::class
}

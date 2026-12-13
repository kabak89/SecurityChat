package com.security.chat.multiplatform.features.call.domain.di

import com.security.chat.multiplatform.features.call.domain.CallModel
import com.security.chat.multiplatform.features.call.domain.CallModelImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.callDomainModule() {
    scopedOf(::CallModelImpl) bind CallModel::class
}

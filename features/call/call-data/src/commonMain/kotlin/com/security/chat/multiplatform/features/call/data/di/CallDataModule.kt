package com.security.chat.multiplatform.features.call.data.di

import com.security.chat.multiplatform.features.call.data.CallManagerImpl
import com.security.chat.multiplatform.features.call.data.CallRepoImpl
import com.security.chat.multiplatform.features.call.domain.CallManager
import com.security.chat.multiplatform.features.call.domain.repo.CallRepo
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.callDataModule() {
    scopedOf(::CallManagerImpl) bind CallManager::class
    scopedOf(::CallRepoImpl) bind CallRepo::class
}

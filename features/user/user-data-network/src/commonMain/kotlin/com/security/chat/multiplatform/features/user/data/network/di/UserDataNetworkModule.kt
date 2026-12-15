package com.security.chat.multiplatform.features.user.data.network.di

import com.security.chat.multiplatform.features.user.data.network.UserNetworkManager
import com.security.chat.multiplatform.features.user.data.network.UserNetworkManagerImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.userDataNetworkModule() {
    scopedOf(::UserNetworkManagerImpl) bind UserNetworkManager::class
}

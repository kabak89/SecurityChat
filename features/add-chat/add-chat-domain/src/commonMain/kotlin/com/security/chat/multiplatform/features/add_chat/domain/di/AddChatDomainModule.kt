package com.security.chat.multiplatform.features.add_chat.domain.di

import com.security.chat.multiplatform.features.add_chat.domain.CreateChatModel
import com.security.chat.multiplatform.features.add_chat.domain.CreateChatModelImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.addChatDomainModule() {
    scopedOf(::CreateChatModelImpl) bind CreateChatModel::class
}

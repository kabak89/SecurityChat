package com.security.chat.multiplatform.features.chats.domain.di

import com.security.chat.multiplatform.features.chats.domain.ChatsModel
import com.security.chat.multiplatform.features.chats.domain.ChatsModelImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.chatsDomainModule() {
    scopedOf(::ChatsModelImpl) bind ChatsModel::class
}

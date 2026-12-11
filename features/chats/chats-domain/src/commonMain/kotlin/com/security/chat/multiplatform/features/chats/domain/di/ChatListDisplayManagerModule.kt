package com.security.chat.multiplatform.features.chats.domain.di

import com.security.chat.multiplatform.features.chats.domain.ChatListDisplayManager
import com.security.chat.multiplatform.features.chats.domain.ChatListDisplayManagerImpl
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

public val chatListDisplayManagerModule: Module =
    module {
        singleOf(::ChatListDisplayManagerImpl) bind ChatListDisplayManager::class
    }

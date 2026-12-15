package com.security.chat.multiplatform.features.chats.data.di

import com.security.chat.multiplatform.features.chats.data.repoimpl.ChatsRepoImpl
import com.security.chat.multiplatform.features.chats.domain.repo.ChatsRepo
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.chatsDataModule() {
    scopedOf(::ChatsRepoImpl) bind ChatsRepo::class
}

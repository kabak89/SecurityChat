package com.security.chat.multiplatform.features.chat_info.data.di

import com.security.chat.multiplatform.features.chat_info.data.repository.ChatInfoRepositoryImpl
import com.security.chat.multiplatform.features.chat_info.domain.repository.ChatInfoRepository
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.chatInfoDataModule() {
    scopedOf(::ChatInfoRepositoryImpl) bind ChatInfoRepository::class
}

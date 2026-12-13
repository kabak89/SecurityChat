package com.security.chat.multiplatform.features.chat.data.di

import com.security.chat.multiplatform.features.chat.data.repoimpl.ChatRepoImpl
import com.security.chat.multiplatform.features.chat.domain.repo.ChatRepo
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.chatDataModule() {
    scopedOf(::ChatRepoImpl) bind ChatRepo::class
}

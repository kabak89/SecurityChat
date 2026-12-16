package com.security.chat.multiplatform.features.add_chat.data.di

import com.security.chat.multiplatform.features.add_chat.data.repoimpl.AddChatRepoImpl
import com.security.chat.multiplatform.features.add_chat.domain.repo.AddChatRepo
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.addChatDataModule() {
    factoryOf(::AddChatRepoImpl) bind AddChatRepo::class
}

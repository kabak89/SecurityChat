package com.security.chat.multiplatform.features.chat.data.di

import com.security.chat.multiplatform.common.core.component.SCOPE_ID_APP
import com.security.chat.multiplatform.features.chat.data.DirectMessageSender
import com.security.chat.multiplatform.features.chat.data.repoimpl.ChatDraftRepoImpl
import com.security.chat.multiplatform.features.chat.data.repoimpl.ChatRepoImpl
import com.security.chat.multiplatform.features.chat.domain.repo.ChatDraftRepo
import com.security.chat.multiplatform.features.chat.domain.repo.ChatRepo
import org.koin.core.module.Module
import org.koin.core.module.dsl.scopedOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind
import org.koin.dsl.module

public val chatAppDataModule: Module =
    module {
        singleOf(::DirectMessageSender)
        single<ChatDraftRepo> {
            ChatDraftRepoImpl(
                storage = get(),
                chatStorage = get(),
                userStorage = get(),
                fileManager = get(),
                appScope = get(named(SCOPE_ID_APP)),
            )
        }
    }

public fun ScopeDSL.chatDataModule() {
    scopedOf(::ChatRepoImpl) bind ChatRepo::class
}

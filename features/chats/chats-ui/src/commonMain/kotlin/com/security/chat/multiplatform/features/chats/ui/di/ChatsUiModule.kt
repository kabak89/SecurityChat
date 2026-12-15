package com.security.chat.multiplatform.features.chats.ui.di

import com.security.chat.multiplatform.features.chats.ui.screens.chatlist.ChatListViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.ScopeDSL

public fun ScopeDSL.chatsUiModule() {
    viewModelOf(::ChatListViewModel)
}

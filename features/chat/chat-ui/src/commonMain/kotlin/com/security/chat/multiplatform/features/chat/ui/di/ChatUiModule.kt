package com.security.chat.multiplatform.features.chat.ui.di

import com.security.chat.multiplatform.features.chat.ui.screens.comments.CommentsViewModel
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.GroupChatViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.ScopeDSL

public fun ScopeDSL.chatUiModule() {
    viewModelOf(::GroupChatViewModel)
}

public fun ScopeDSL.commentsUiModule() {
    viewModelOf(::CommentsViewModel)
}

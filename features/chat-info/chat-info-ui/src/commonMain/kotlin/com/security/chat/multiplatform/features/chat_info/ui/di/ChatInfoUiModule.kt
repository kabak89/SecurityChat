package com.security.chat.multiplatform.features.chat_info.ui.di

import com.security.chat.multiplatform.features.chat_info.ui.screens.addmember.AddMemberViewModel
import com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo.ChatInfoViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.ScopeDSL

public fun ScopeDSL.chatInfoUiModule() {
    viewModelOf(::ChatInfoViewModel)
    viewModelOf(::AddMemberViewModel)
}

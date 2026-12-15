package com.security.chat.multiplatform.features.add_chat.ui.di

import com.security.chat.multiplatform.features.add_chat.ui.AddChatViewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.ScopeDSL

public fun ScopeDSL.addChatUiModule() {
    viewModelOf(::AddChatViewModel)
}

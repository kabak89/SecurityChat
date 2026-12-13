package com.security.chat.multiplatform.features.chats.ui.screens.chats

import androidx.compose.runtime.Composable
import com.security.chat.multiplatform.common.core.ui.AppChildStack
import com.security.chat.multiplatform.features.chats.component.api.ChatsComponent
import com.security.chat.multiplatform.features.chats.ui.screens.chatlist.ChatListScreen

@Composable
public fun ChatsRootScreen(
    component: ChatsComponent,
) {
    AppChildStack(
        stack = component.childStack,
        backHandler = component.backHandler,
        onBack = component::onBackClicked,
        content = { child ->
            when (child) {
                is ChatsComponent.Child.ChatList -> ChatListScreen(
                    component = child.component,
                )
            }
        },
    )
}

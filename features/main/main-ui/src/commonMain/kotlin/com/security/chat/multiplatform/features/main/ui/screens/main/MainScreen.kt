package com.security.chat.multiplatform.features.main.ui.screens.main

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.security.chat.multiplatform.common.core.ui.AppChildStack
import com.security.chat.multiplatform.features.add_chat.ui.AddChatScreen
import com.security.chat.multiplatform.features.chat.ui.screens.root.ChatRootScreen
import com.security.chat.multiplatform.features.chat_info.ui.screens.root.ChatInfoRootScreen
import com.security.chat.multiplatform.features.chats.ui.screens.chats.ChatsRootScreen
import com.security.chat.multiplatform.features.main.component.api.MainComponent
import com.security.chat.multiplatform.features.settings.ui.screens.root.SettingsRootScreen

@Composable
public fun MainScreen(
    component: MainComponent,
) {
    AppChildStack(
        modifier = Modifier
            .fillMaxSize(),
        stack = component.childStack,
        backHandler = component.backHandler,
        onBack = component::onBackClicked,
        content = { child ->
            when (child) {
                is MainComponent.Child.Chats -> ChatsRootScreen(component = child.component)
                is MainComponent.Child.Chat -> ChatRootScreen(component = child.component)
                is MainComponent.Child.AddChat -> AddChatScreen(component = child.component)
                is MainComponent.Child.ChatInfo -> ChatInfoRootScreen(component = child.component)
                is MainComponent.Child.Settings -> SettingsRootScreen(component = child.component)
            }
        },
    )
}

package com.security.chat.multiplatform.features.chat.ui.screens.root

import androidx.compose.runtime.Composable
import com.security.chat.multiplatform.common.core.ui.AppChildStack
import com.security.chat.multiplatform.features.call.ui.screens.root.CallRootScreen
import com.security.chat.multiplatform.features.chat.component.api.ChatComponent
import com.security.chat.multiplatform.features.chat.ui.screens.comments.CommentsScreen
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.GroupChatScreen

@Composable
public fun ChatRootScreen(
    component: ChatComponent,
    showBackButton: Boolean = true,
    onFullscreenImageChanged: (Boolean) -> Unit = {},
) {
    AppChildStack(
        stack = component.childStack,
        backHandler = component.backHandler,
        onBack = component::onBackClicked,
        content = { child ->
            when (child) {
                is ChatComponent.Child.GroupChat -> GroupChatScreen(
                    component = child.component,
                    showBackButton = showBackButton,
                    onFullscreenImageChanged = onFullscreenImageChanged,
                )

                is ChatComponent.Child.Comments -> CommentsScreen(
                    component = child.component,
                )

                is ChatComponent.Child.Call -> CallRootScreen(
                    component = child.component,
                )
            }
        },
    )
}

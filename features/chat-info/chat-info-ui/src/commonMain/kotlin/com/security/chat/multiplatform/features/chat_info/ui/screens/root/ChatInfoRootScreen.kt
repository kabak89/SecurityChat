package com.security.chat.multiplatform.features.chat_info.ui.screens.root

import androidx.compose.runtime.Composable
import com.security.chat.multiplatform.common.core.ui.AppChildStack
import com.security.chat.multiplatform.features.chat_info.component.api.ChatInfoComponent
import com.security.chat.multiplatform.features.chat_info.ui.screens.addmember.AddMemberScreen
import com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo.ChatInfoScreen

@Composable
public fun ChatInfoRootScreen(
    component: ChatInfoComponent,
) {
    AppChildStack(
        stack = component.childStack,
        backHandler = component.backHandler,
        onBack = component::onBackClicked,
        content = { child ->
            when (child) {
                is ChatInfoComponent.Child.ChatInfoMain -> {
                    ChatInfoScreen(
                        component = child.component,
                    )
                }

                is ChatInfoComponent.Child.AddMember -> {
                    AddMemberScreen(
                        component = child.component,
                    )
                }
            }
        },
    )
}

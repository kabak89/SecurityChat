package com.security.chat.multiplatform.features.chats.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.chats.component.api.ChatListComponent
import com.security.chat.multiplatform.features.chats.domain.ChatsModel
import com.security.chat.multiplatform.features.chats.ui.di.chatsUiModule
import org.koin.core.scope.Scope

public class ChatListComponentImpl(
    parentScope: Scope,
    private val onAdd: () -> Unit,
    private val onGroupChatClick: (chatId: String) -> Unit,
    private val onSettingsClick: () -> Unit,
    componentContext: ComponentContext,
) : ChatListComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_CHAT_LIST,
        scopeDefinitions = {
            chatsUiModule()
        },
    ) {

    init {
        doOnCreate {
            val chatsModel: ChatsModel = getDiScope().get()
            chatsModel.start(parentScope = componentCoroutineScope)
        }
    }

    override fun onAddClicked() {
        onAdd()
    }

    override fun onGroupChatClicked(chatId: String) {
        onGroupChatClick(chatId)
    }

    override fun onSettingsClicked() {
        onSettingsClick()
    }
}

public const val SCOPE_ID_CHAT_LIST: String = "SCOPE_ID_CHAT_LIST"

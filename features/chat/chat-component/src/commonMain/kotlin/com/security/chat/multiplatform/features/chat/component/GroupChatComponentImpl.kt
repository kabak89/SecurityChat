package com.security.chat.multiplatform.features.chat.component

import com.arkivanov.decompose.ComponentContext
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.chat.component.api.GroupChatComponent
import com.security.chat.multiplatform.features.chat.data.di.chatDataModule
import com.security.chat.multiplatform.features.chat.domain.GroupChatModel
import com.security.chat.multiplatform.features.chat.domain.di.chatDomainModule
import com.security.chat.multiplatform.features.chat.ui.di.chatUiModule
import com.security.chat.multiplatform.features.push.domain.chatNotificationKey
import org.koin.core.scope.Scope

public class GroupChatComponentImpl(
    override val chatId: String,
    private val onComments: (String) -> Unit,
    private val initialText: String? = null,
    private val onExit: () -> Unit,
    private val onMore: () -> Unit,
    private val onCall: () -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : GroupChatComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_GROUP_CHAT,
        scopeDefinitions = {
            chatUiModule()
            chatDomainModule()
            chatDataModule()
        },
    ) {

    init {
        val model = getDiScope().get<GroupChatModel>()
        bindMessageFeed(model = model, notificationKey = chatNotificationKey(chatId, null)) {
            model.start(parentScope = componentCoroutineScope)
            model.setChatId(id = chatId, initialText = initialText)
        }
    }

    override fun onExitClicked() {
        onExit()
    }

    override fun onMoreClicked() {
        onMore()
    }

    override fun onCallClicked() {
        onCall()
    }

    override fun onCommentsClicked(messageId: String) {
        onComments(messageId)
    }
}

private const val SCOPE_ID_GROUP_CHAT: String = "SCOPE_ID_GROUP_CHAT"

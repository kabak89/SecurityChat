package com.security.chat.multiplatform.features.chat.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.subscribe
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.chat.component.api.GroupChatComponent
import com.security.chat.multiplatform.features.chat.data.di.chatDataModule
import com.security.chat.multiplatform.features.chat.domain.GroupChatModel
import com.security.chat.multiplatform.features.chat.domain.di.chatDomainModule
import com.security.chat.multiplatform.features.chat.ui.di.chatUiModule
import com.security.chat.multiplatform.features.push.domain.PushModel
import org.koin.core.scope.Scope

public class GroupChatComponentImpl(
    override val chatId: String,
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
        val groupChatModel = getDiScope().get<GroupChatModel>()
        val pushModel = getDiScope().get<PushModel>()
        lifecycle.subscribe(
            onCreate = {
                groupChatModel.start(parentScope = componentCoroutineScope)
                groupChatModel.setChatId(chatId)
                if (initialText != null) {
                    groupChatModel.setCurrentMessageText(initialText)
                }
            },
            onResume = {
                pushModel.setShowNotificationsForChat(chatId = chatId, show = false)
                pushModel.clearNotificationsForChat(chatId)
            },
            onPause = {
                pushModel.setShowNotificationsForChat(chatId = chatId, show = true)
            },
        )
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
}

private const val SCOPE_ID_GROUP_CHAT: String = "SCOPE_ID_GROUP_CHAT"

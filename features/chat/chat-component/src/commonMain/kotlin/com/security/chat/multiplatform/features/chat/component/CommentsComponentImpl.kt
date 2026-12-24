package com.security.chat.multiplatform.features.chat.component

import com.arkivanov.decompose.ComponentContext
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.chat.component.api.CommentsComponent
import com.security.chat.multiplatform.features.chat.data.di.chatDataModule
import com.security.chat.multiplatform.features.chat.domain.CommentsModel
import com.security.chat.multiplatform.features.chat.domain.di.commentsDomainModule
import com.security.chat.multiplatform.features.chat.ui.di.commentsUiModule
import com.security.chat.multiplatform.features.push.domain.chatNotificationKey
import org.koin.core.scope.Scope

internal class CommentsComponentImpl(
    override val chatId: String,
    override val sourceMessageId: String,
    private val onExit: () -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : CommentsComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_COMMENTS,
        scopeDefinitions = {
            commentsUiModule()
            commentsDomainModule()
            chatDataModule()
        },
    ) {

    init {
        val model = getDiScope().get<CommentsModel>()
        bindMessageFeed(
            model = model,
            notificationKey = chatNotificationKey(chatId, sourceMessageId),
        ) {
            model.start(parentScope = componentCoroutineScope)
            model.setSource(chatId = chatId, sourceMessageId = sourceMessageId)
        }
    }

    override fun onExitClicked() {
        onExit()
    }
}

private const val SCOPE_ID_COMMENTS: String = "SCOPE_ID_COMMENTS"

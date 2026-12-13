package com.security.chat.multiplatform.features.chat_info.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.chat_info.component.api.ChatInfoMainComponent
import com.security.chat.multiplatform.features.chat_info.domain.ChatInfoModel
import com.security.chat.multiplatform.features.chat_info.domain.di.chatInfoDomainModule
import com.security.chat.multiplatform.features.chat_info.ui.di.chatInfoUiModule
import org.koin.core.scope.Scope

public class ChatInfoMainComponentImpl(
    override val chatId: String,
    parentScope: Scope,
    private val onBack: () -> Unit,
    private val onAddMembers: () -> Unit,
    componentContext: ComponentContext,
) : ChatInfoMainComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        scopeId = SCOPE_ID_CHAT_INFO_MAIN,
        scopeDefinitions = {
            chatInfoUiModule()
            chatInfoDomainModule()
        },
    ) {

    init {
        getDiScope().linkTo(parentScope)
        doOnCreate {
            val chatInfoModel: ChatInfoModel = getDiScope().get()
            chatInfoModel.start(parentScope = componentCoroutineScope)
        }
    }

    override fun onBackClicked() {
        onBack()
    }

    override fun onAddMembersClicked() {
        onAddMembers()
    }
}

private const val SCOPE_ID_CHAT_INFO_MAIN: String = "SCOPE_ID_CHAT_INFO_MAIN"

package com.security.chat.multiplatform.features.add_chat.component

import com.arkivanov.decompose.ComponentContext
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.add_chat.component.api.AddChatComponent
import com.security.chat.multiplatform.features.add_chat.data.di.addChatDataModule
import com.security.chat.multiplatform.features.add_chat.domain.CreateChatModel
import com.security.chat.multiplatform.features.add_chat.domain.di.addChatDomainModule
import com.security.chat.multiplatform.features.add_chat.ui.di.addChatUiModule
import org.koin.core.scope.Scope

public class AddChatComponentImpl(
    private val onBack: () -> Unit,
    private val onGroupChatCreate: (chatId: String) -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : AddChatComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_ADD_CHAT,
        scopeDefinitions = {
            addChatDomainModule()
            addChatDataModule()
            addChatUiModule()
        },
    ) {

    init {
        val createChatModel: CreateChatModel = getDiScope().get()
        createChatModel.start(parentScope = componentCoroutineScope)
    }

    override fun onBackClicked() {
        onBack()
    }

    override fun onGroupChatCreated(chatId: String) {
        onGroupChatCreate(chatId)
    }
}

public const val SCOPE_ID_ADD_CHAT: String = "SCOPE_ID_ADD_CHAT"

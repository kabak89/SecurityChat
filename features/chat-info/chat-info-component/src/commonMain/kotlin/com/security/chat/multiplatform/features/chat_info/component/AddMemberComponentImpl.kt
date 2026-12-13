package com.security.chat.multiplatform.features.chat_info.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.chat_info.component.api.AddMemberComponent
import com.security.chat.multiplatform.features.chat_info.domain.AddMemberModel
import com.security.chat.multiplatform.features.chat_info.domain.di.chatInfoDomainModule
import com.security.chat.multiplatform.features.chat_info.ui.di.chatInfoUiModule
import org.koin.core.scope.Scope

public class AddMemberComponentImpl(
    override val chatId: String,
    parentScope: Scope,
    private val onBack: () -> Unit,
    componentContext: ComponentContext,
) : AddMemberComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        scopeId = SCOPE_ID_ADD_MEMBER,
        scopeDefinitions = {
            chatInfoUiModule()
            chatInfoDomainModule()
        },
    ) {

    init {
        getDiScope().linkTo(parentScope)
        doOnCreate {
            val addMemberModel: AddMemberModel = getDiScope().get()
            addMemberModel.start(parentScope = componentCoroutineScope)
        }
    }

    override fun onBackClicked() {
        onBack()
    }

    override fun onMembersAdded() {
        onBack()
    }
}

private const val SCOPE_ID_ADD_MEMBER: String = "SCOPE_ID_ADD_MEMBER"

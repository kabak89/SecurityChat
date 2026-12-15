package com.security.chat.multiplatform.features.call.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.call.component.api.CallMainComponent
import com.security.chat.multiplatform.features.call.data.di.callDataModule
import com.security.chat.multiplatform.features.call.domain.CallModel
import com.security.chat.multiplatform.features.call.domain.di.callDomainModule
import com.security.chat.multiplatform.features.call.ui.di.callUiModule
import org.koin.core.scope.Scope

internal class CallMainComponentImpl(
    override val chatId: String,
    private val onBack: () -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : CallMainComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_CALL_MAIN,
        scopeDefinitions = {
            callUiModule()
            callDomainModule()
            callDataModule()
        },
    ) {

    init {
        doOnCreate {
            val callModel: CallModel = getDiScope().get()
            callModel.start(parentScope = componentCoroutineScope)
        }
    }

    override fun onBackClicked() {
        onBack()
    }
}

private const val SCOPE_ID_CALL_MAIN: String = "SCOPE_ID_CALL_MAIN"

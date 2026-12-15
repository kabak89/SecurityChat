package com.security.chat.multiplatform.features.profile.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.profile.component.api.DeleteProfileComponent
import com.security.chat.multiplatform.features.profile.domain.DeleteProfileModel
import org.koin.core.scope.Scope

internal class DeleteProfileComponentImpl(
    parentScope: Scope,
    componentContext: ComponentContext,
    private val onExit: () -> Unit,
) : DeleteProfileComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_DELETE_PROFILE,
    ) {

    init {
        doOnCreate {
            val deleteProfileModel: DeleteProfileModel = getDiScope().get()
            deleteProfileModel.start(parentScope = componentCoroutineScope)
        }
    }

    override fun onBackClicked() {
        onExit()
    }
}

public const val SCOPE_ID_DELETE_PROFILE: String = "SCOPE_ID_DELETE_PROFILE"

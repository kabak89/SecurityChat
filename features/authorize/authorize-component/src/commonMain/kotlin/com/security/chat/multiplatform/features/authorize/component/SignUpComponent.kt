package com.security.chat.multiplatform.features.authorize.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.authorize.component.api.SignUpComponent
import com.security.chat.multiplatform.features.authorize.component.api.UserState
import com.security.chat.multiplatform.features.authorize.domain.SignUpModel
import org.koin.core.scope.Scope

public class SignUpComponentImpl(
    private val goToSignIn: () -> Unit,
    private val onSignedUp: (userState: UserState) -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : SignUpComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_SIGN_UP,
    ) {

    init {
        doOnCreate {
            val signUpModel: SignUpModel = getDiScope().get()
            signUpModel.start(parentScope = componentCoroutineScope)
        }
    }

    override fun onSignInClicked() {
        goToSignIn()
    }

    override fun onSuccessfulSignUp(userState: UserState) {
        onSignedUp(userState)
    }

}

public const val SCOPE_ID_SIGN_UP: String = "SCOPE_ID_SIGN_UP"
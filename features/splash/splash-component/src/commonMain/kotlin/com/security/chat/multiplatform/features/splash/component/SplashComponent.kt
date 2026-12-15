package com.security.chat.multiplatform.features.splash.component

import com.arkivanov.decompose.ComponentContext
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.splash.data.di.splashDataModule
import com.security.chat.multiplatform.features.splash.domain.SplashModel
import com.security.chat.multiplatform.features.splash.domain.di.splashDomainModule
import com.security.chat.multiplatform.features.splash.ui.di.splashUiModule
import org.koin.core.scope.Scope

public class SplashComponentImpl(
    private val onSplashFinished: (userState: UserState) -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : SplashComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_SPLASH,
        scopeDefinitions = {
            splashDomainModule()
            splashUiModule()
            splashDataModule()
        },
    ) {

    init {
        val splashModel: SplashModel = getDiScope().get()
        splashModel.start(parentScope = componentCoroutineScope)
    }

    override fun onFinished(userState: UserState) {
        onSplashFinished(userState)
    }
}

public const val SCOPE_ID_SPLASH: String = "SCOPE_ID_SPLASH"
package com.security.chat.multiplatform.features.onboarding.component

import com.arkivanov.decompose.ComponentContext
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.mesh.data.startMeshBluetooth
import com.security.chat.multiplatform.features.onboarding.component.api.OnboardingMainComponent
import org.koin.core.scope.Scope

internal class OnboardingMainComponentImpl(
    private val onOnboardingFinished: () -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : OnboardingMainComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_ONBOARDING_MAIN,
    ) {

    override fun onFinish() {
        startMeshBluetooth()
        onOnboardingFinished()
    }

}

public const val SCOPE_ID_ONBOARDING_MAIN: String = "SCOPE_ID_ONBOARDING_MAIN"

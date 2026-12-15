package com.security.chat.multiplatform.features.call.component

import com.arkivanov.decompose.ComponentContext
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.call.component.api.PermissionsComponent
import com.security.chat.multiplatform.features.call.ui.di.callUiModule
import org.koin.core.scope.Scope

internal class PermissionsComponentImpl(
    private val onBack: () -> Unit,
    private val onGranted: () -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : PermissionsComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_CALL_PERMISSIONS,
        scopeDefinitions = {
            callUiModule()
        },
    ) {

    override fun onBackClicked() {
        onBack()
    }

    override fun onPermissionsGranted() {
        onGranted()
    }
}

private const val SCOPE_ID_CALL_PERMISSIONS: String = "SCOPE_ID_CALL_PERMISSIONS"

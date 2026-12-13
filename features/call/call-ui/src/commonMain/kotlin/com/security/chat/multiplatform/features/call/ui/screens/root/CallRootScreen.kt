package com.security.chat.multiplatform.features.call.ui.screens.root

import androidx.compose.runtime.Composable
import com.security.chat.multiplatform.common.core.ui.AppChildStack
import com.security.chat.multiplatform.features.call.component.api.CallComponent
import com.security.chat.multiplatform.features.call.ui.screens.call.CallScreen
import com.security.chat.multiplatform.features.call.ui.screens.permissions.PermissionsScreen

@Composable
public fun CallRootScreen(
    component: CallComponent,
) {
    AppChildStack(
        stack = component.childStack,
        backHandler = component.backHandler,
        onBack = component::onBackClicked,
    ) { child ->
        when (child) {
            is CallComponent.Child.Permissions -> PermissionsScreen(component = child.component)
            is CallComponent.Child.Main -> CallScreen(component = child.component)
        }
    }
}

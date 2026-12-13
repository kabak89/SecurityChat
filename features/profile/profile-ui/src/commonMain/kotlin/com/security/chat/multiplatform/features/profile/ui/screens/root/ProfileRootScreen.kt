package com.security.chat.multiplatform.features.profile.ui.screens.root

import androidx.compose.runtime.Composable
import com.security.chat.multiplatform.common.core.ui.AppChildStack
import com.security.chat.multiplatform.features.profile.component.api.ProfileComponent
import com.security.chat.multiplatform.features.profile.ui.screens.deleteprofile.DeleteProfileScreen
import com.security.chat.multiplatform.features.profile.ui.screens.main.ProfileMainScreen

@Composable
public fun ProfileRootScreen(
    component: ProfileComponent,
) {
    AppChildStack(
        stack = component.childStack,
        backHandler = component.backHandler,
        onBack = component::onBackClicked,
        content = { child ->
            when (child) {
                is ProfileComponent.Child.ProfileMain -> {
                    ProfileMainScreen(
                        component = child.component,
                    )
                }

                is ProfileComponent.Child.DeleteProfile -> {
                    DeleteProfileScreen(
                        component = child.component,
                    )
                }
            }
        },
    )
}

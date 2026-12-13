package com.security.chat.multiplatform.features.onboarding.ui.screens.root

import androidx.compose.runtime.Composable
import com.security.chat.multiplatform.common.core.ui.AppChildStack
import com.security.chat.multiplatform.features.onboarding.component.api.OnboardingComponent
import com.security.chat.multiplatform.features.onboarding.ui.screens.notificationpermission.NotificationPermissionScreen
import com.security.chat.multiplatform.features.onboarding.ui.screens.welcome.WelcomeScreen

@Composable
public fun OnboardingRootScreen(
    component: OnboardingComponent,
) {
    AppChildStack(
        stack = component.childStack,
        backHandler = component.backHandler,
        onBack = component::onBackClicked,
        content = { child ->
            when (child) {
                is OnboardingComponent.Child.Welcome -> {
                    WelcomeScreen(component = child.component)
                }

                is OnboardingComponent.Child.OnboardingMain -> {
                    NotificationPermissionScreen(
                        component = child.component,
                    )
                }
            }
        },
    )
}

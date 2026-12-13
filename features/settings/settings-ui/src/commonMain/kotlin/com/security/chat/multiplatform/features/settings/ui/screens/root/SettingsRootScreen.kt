package com.security.chat.multiplatform.features.settings.ui.screens.root

import androidx.compose.runtime.Composable
import com.security.chat.multiplatform.common.core.ui.AppChildStack
import com.security.chat.multiplatform.features.mesh.ui.screens.logs.LogsScreen
import com.security.chat.multiplatform.features.profile.ui.screens.root.ProfileRootScreen
import com.security.chat.multiplatform.features.settings.component.api.SettingsComponent
import com.security.chat.multiplatform.features.settings.ui.screens.main.SettingsMainScreen
import com.security.chat.multiplatform.features.settings.ui.screens.notifications.NotificationsScreen
import com.security.chat.multiplatform.features.settings.ui.screens.theme.ThemeScreen

@Composable
public fun SettingsRootScreen(
    component: SettingsComponent,
) {
    AppChildStack(
        stack = component.childStack,
        backHandler = component.backHandler,
        onBack = component::onBackClicked,
        content = { child ->
            when (child) {
                is SettingsComponent.Child.SettingsMain -> {
                    SettingsMainScreen(
                        component = child.component,
                    )
                }

                is SettingsComponent.Child.Theme -> {
                    ThemeScreen(
                        component = child.component,
                    )
                }

                is SettingsComponent.Child.Profile -> {
                    ProfileRootScreen(
                        component = child.component,
                    )
                }

                is SettingsComponent.Child.Notifications -> {
                    NotificationsScreen(
                        component = child.component,
                    )
                }

                SettingsComponent.Child.Logs -> LogsScreen(onBackClicked = component::onBackClicked)
            }
        },
    )
}

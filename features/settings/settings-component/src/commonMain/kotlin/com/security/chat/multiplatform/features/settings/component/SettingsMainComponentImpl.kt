package com.security.chat.multiplatform.features.settings.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.settings.component.api.SettingsMainComponent
import com.security.chat.multiplatform.features.settings.domain.SettingsModel
import org.koin.core.scope.Scope

internal class SettingsMainComponentImpl(
    private val onExit: () -> Unit,
    private val onGoToTheme: () -> Unit,
    private val onGoToNotifications: () -> Unit,
    private val onGoToProfile: () -> Unit,
    private val onGoToLogs: () -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : SettingsMainComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_SETTINGS_MAIN,
    ) {

    init {
        doOnCreate {
            val settingsModel: SettingsModel = getDiScope().get()
            settingsModel.start(parentScope = componentCoroutineScope)
        }
    }

    override fun onExitClicked() {
        onExit()
    }

    override fun onGoToThemeClicked() {
        onGoToTheme()
    }

    override fun onGoToProfileClicked() {
        onGoToProfile()
    }

    override fun onGoToNotificationsClicked() {
        onGoToNotifications()
    }

    override fun onGoToLogsClicked() {
        onGoToLogs()
    }

}

public const val SCOPE_ID_SETTINGS_MAIN: String = "SCOPE_ID_SETTINGS_MAIN"

package com.security.chat.multiplatform

import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.decompose.extensions.compose.lifecycle.LifecycleController
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.security.chat.multiplatform.applifecycle.AppLifecycleChanger
import com.security.chat.multiplatform.di.initDI
import com.security.chat.multiplatform.di.startMeshMessages
import com.security.chat.multiplatform.di.startOutgoingMessages
import com.security.chat.multiplatform.features.mesh.data.startMeshBluetooth
import com.security.chat.multiplatform.features.root.component.RootComponentImpl
import com.security.chat.multiplatform.features.root.ui.screens.root.RootContent
import org.koin.core.component.KoinComponent
import javax.swing.SwingUtilities

public fun main() {
    initDI()
    startOutgoingMessages()
    startMeshMessages()
    startMeshBluetooth()

    val lifecycle = LifecycleRegistry()

    lifecycle.doOnCreate {
        val appLifecycleChanger: AppLifecycleChanger = DiInjector().getKoin().get()
        appLifecycleChanger.onAppStarted()
    }

    val root = runOnUiThread {
        RootComponentImpl(
            componentContext = DefaultComponentContext(
                lifecycle = lifecycle,
            ),
            initialDeepLink = null,
        )
    }

    application {
        val windowState = rememberWindowState()

        Window(
            onCloseRequest = ::exitApplication,
            state = windowState,
            title = "Security Chat",
            content = {
                LifecycleController(
                    lifecycleRegistry = lifecycle,
                    windowState = windowState,
                    windowInfo = LocalWindowInfo.current,
                )
                RootContent(root)
            },
        )
    }
}

internal fun <T> runOnUiThread(block: () -> T): T {
    if (SwingUtilities.isEventDispatchThread()) {
        return block()
    }

    var error: Throwable? = null
    var result: T? = null

    SwingUtilities.invokeAndWait {
        try {
            result = block()
        } catch (e: Throwable) {
            error = e
        }
    }

    error?.also { throw it }

    @Suppress("UNCHECKED_CAST")
    return result as T
}

private class DiInjector : KoinComponent

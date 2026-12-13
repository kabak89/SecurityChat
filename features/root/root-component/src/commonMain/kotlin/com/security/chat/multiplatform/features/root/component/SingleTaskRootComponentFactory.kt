package com.security.chat.multiplatform.features.root.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.create
import com.arkivanov.essenty.lifecycle.destroy
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.security.chat.multiplatform.features.root.component.api.RootComponent

/**
 * A single-task host can be relaunched before the previous host is destroyed.
 * Stop its entire component tree before starting the same feature models again.
 */
public class SingleTaskRootComponentFactory {

    private var activeLifecycle: LifecycleRegistry? = null

    public fun create(
        componentContext: ComponentContext,
        initialDeepLink: RootComponent.DeepLink?,
    ): RootComponent {
        activeLifecycle?.let { previous ->
            /** Essenty ignores destroy() if the host has not yet dispatched onCreate. */
            previous.create()
            previous.destroy()
        }

        val hostLifecycle = componentContext.lifecycle
        val lifecycle = LifecycleRegistry()
        activeLifecycle = lifecycle
        hostLifecycle.subscribe(lifecycle)
        lifecycle.doOnDestroy {
            hostLifecycle.unsubscribe(lifecycle)
            if (activeLifecycle === lifecycle) activeLifecycle = null
        }

        return RootComponentImpl(
            initialDeepLink = initialDeepLink,
            componentContext = componentContext.componentContextFactory(
                lifecycle = lifecycle,
                stateKeeper = componentContext.stateKeeper,
                instanceKeeper = componentContext.instanceKeeper,
                backHandler = componentContext.backHandler,
            ),
        )
    }
}

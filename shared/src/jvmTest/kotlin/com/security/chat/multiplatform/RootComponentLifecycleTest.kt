package com.security.chat.multiplatform

import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.destroy
import com.arkivanov.essenty.lifecycle.resume
import com.arkivanov.essenty.lifecycle.stop
import com.security.chat.multiplatform.applifecycle.AppLifecycleChanger
import com.security.chat.multiplatform.common.core.component.SCOPE_ID_APP
import com.security.chat.multiplatform.common.core.network.LogoutErrorBroadcaster
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.settings.EncryptedSettings
import com.security.chat.multiplatform.common.settings.PublicSettings
import com.security.chat.multiplatform.di.commonAppDiModules
import com.security.chat.multiplatform.fake.MemorySettings
import com.security.chat.multiplatform.features.push.domain.PushModel
import com.security.chat.multiplatform.features.root.component.SingleTaskRootComponentFactory
import com.security.chat.multiplatform.features.root.component.api.RootComponent
import com.security.chat.multiplatform.features.settings.data.storage.SettingsStorage
import com.security.chat.multiplatform.features.settings.data.storage.entity.ThemeSM
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.mock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.qualifier.named
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

class RootComponentLifecycleTest {

    private val rootFactory = SingleTaskRootComponentFactory()

    @Test
    fun `relaunch before activity destruction replaces the root and keeps settings active`() {
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val logout = MutableSharedFlow<Unit>()
            val overrides = module {
                single<CoroutineScope>(named(SCOPE_ID_APP)) { backgroundScope }
                single<EncryptedSettings> { MemorySettings() }
                single<PublicSettings> { MemorySettings() }
                single<DispatcherProviderInterface> {
                    object : DispatcherProviderInterface {
                        override val Default = dispatcher
                        override val IO = dispatcher
                        override val Unconfined = dispatcher
                        override val Main = Dispatchers.Main
                    }
                }
                single<PushModel> { mock { everySuspend { registerCurrentToken() } returns Unit } }
                single<LogoutErrorBroadcaster> {
                    object : LogoutErrorBroadcaster {
                        override fun getLogoutFlow() = logout
                    }
                }
            }
            val koin = startKoin { modules(commonAppDiModules + overrides) }.koin
            val first = LifecycleRegistry()
            val second = LifecycleRegistry()
            try {
                val oldRoot = createRoot(first)
                val settings = koin.get<SettingsStorage>()
                runCurrent()
                runOnUiThread { first.stop() }
                assertFalse(oldRoot.getDiScope().closed)
                assertEquals(1, logout.subscriptionCount.value)

                val newRoot = createRoot(second)
                runCurrent()
                assertTrue(oldRoot.getDiScope().closed)
                assertEquals(1, logout.subscriptionCount.value)

                runOnUiThread { first.destroy() }
                runCurrent()
                assertFalse(newRoot.getDiScope().closed)
                assertEquals(1, logout.subscriptionCount.value)

                koin.get<AppLifecycleChanger>().onAppStarted()
                val theme = withTimeout(1.seconds) { settings.getCurrentThemeFlow().first() }
                assertEquals(ThemeSM.Auto, theme)

                runOnUiThread { second.destroy() }
                runCurrent()
                assertTrue(newRoot.getDiScope().closed)
                assertEquals(0, logout.subscriptionCount.value)
            } finally {
                runOnUiThread {
                    first.destroy()
                    second.destroy()
                }
                stopKoin()
            }
        }
    }

    private fun createRoot(lifecycle: LifecycleRegistry): RootComponent {
        return runOnUiThread {
            val root = rootFactory.create(
                initialDeepLink = null,
                componentContext = DefaultComponentContext(lifecycle),
            )
            lifecycle.resume()
            root
        }
    }
}

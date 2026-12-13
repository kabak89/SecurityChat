package com.security.chat.multiplatform

import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.backhandler.BackDispatcher
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.destroy
import com.arkivanov.essenty.lifecycle.pause
import com.arkivanov.essenty.lifecycle.resume
import com.security.chat.multiplatform.common.core.component.SCOPE_ID_APP
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.settings.EncryptedSettings
import com.security.chat.multiplatform.common.settings.PublicSettings
import com.security.chat.multiplatform.di.commonAppDiModules
import com.security.chat.multiplatform.fake.MemorySettings
import com.security.chat.multiplatform.fake.inMemoryDatabaseModule
import com.security.chat.multiplatform.features.call.component.api.CallComponent
import com.security.chat.multiplatform.features.chat.component.api.ChatComponent
import com.security.chat.multiplatform.features.chat.component.api.GroupChatComponent
import com.security.chat.multiplatform.features.chat.domain.GroupChatModel
import com.security.chat.multiplatform.features.chat_info.component.api.ChatInfoComponent
import com.security.chat.multiplatform.features.chat_info.domain.repository.ChatInfoRepository
import com.security.chat.multiplatform.features.chats.component.api.ChatsComponent
import com.security.chat.multiplatform.features.main.component.MainComponentImpl
import com.security.chat.multiplatform.features.main.component.api.MainComponent
import com.security.chat.multiplatform.features.push.data.storage.PushStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.core.qualifier.named
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

class ChatNavigationTest {

    private val lifecycle = LifecycleRegistry()
    private val back = BackDispatcher()

    @Test
    fun `notifications stack independent copies and back restores each draft`() {
        withMain(MainComponent.Params.GroupChat("A")) { main, push ->
            val first = main.activeGroup()
            val firstModel = first.getDiScope().get<GroupChatModel>()
            firstModel.setCurrentMessageText("first A")
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            main.openGroupChat("A")
            assertSame(first, main.activeGroup())
            assertEquals(2, main.childStack.value.items.size)

            main.openGroupChat("B")
            val second = main.activeGroup()
            val secondModel = second.getDiScope().get<GroupChatModel>()
            assertNotSame(firstModel, secondModel)
            secondModel.setCurrentMessageText("B draft")
            assertTrue(push.isNotificationForChatMustBeShown("A"))
            assertFalse(push.isNotificationForChatMustBeShown("B"))

            main.openGroupChat("A")
            val third = main.activeGroup()
            val thirdModel = third.getDiScope().get<GroupChatModel>()
            assertNotSame(firstModel, thirdModel)
            assertEquals("", thirdModel.getCurrentMessageFlow().first())
            thirdModel.setCurrentMessageText("second A")
            assertEquals(4, main.childStack.value.items.size)
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            assertTrue(push.isNotificationForChatMustBeShown("B"))

            assertTrue(back.back())
            assertTrue(third.getDiScope().closed)
            assertSame(second, main.activeGroup())
            assertSame(secondModel, second.getDiScope().get<GroupChatModel>())
            assertEquals("B draft", secondModel.getCurrentMessageFlow().first())
            assertFalse(push.isNotificationForChatMustBeShown("B"))
            assertTrue(push.isNotificationForChatMustBeShown("A"))

            second.onExitClicked()
            assertTrue(second.getDiScope().closed)
            assertSame(first, main.activeGroup())
            assertSame(firstModel, first.getDiScope().get<GroupChatModel>())
            assertEquals("first A", firstModel.getCurrentMessageFlow().first())
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            lifecycle.pause()
            assertTrue(push.isNotificationForChatMustBeShown("A"))
            lifecycle.resume()
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            assertTrue(back.back())
            assertIs<MainComponent.Child.Chats>(main.childStack.value.active.instance)
            assertTrue(push.isNotificationForChatMustBeShown("A"))
        }
    }

    @Test
    fun `notification over chat info preserves both copies of the member screen`() {
        withMain(MainComponent.Params.GroupChat("A")) { main, push ->
            val first = main.openMembers()
            assertTrue(push.isNotificationForChatMustBeShown("A"))
            main.openGroupChat("A")
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            val second = main.openMembers()
            assertNotSame(first, second)
            second.onBackClicked()
            second.onBackClicked()
            assertTrue(second.getDiScope().closed)
            assertTrue(back.back())
            val restored = assertIs<MainComponent.Child.ChatInfo>(
                main.childStack.value.active.instance,
            )
            assertSame(first, restored.component)
            assertIs<ChatInfoComponent.Child.AddMember>(first.childStack.value.active.instance)
            assertTrue(push.isNotificationForChatMustBeShown("A"))
        }
    }

    @Test
    fun `notification over a call opens the conversation and back returns to the call`() {
        withMain(MainComponent.Params.GroupChat("A")) { main, push ->
            val first = main.openCall()
            assertTrue(push.isNotificationForChatMustBeShown("A"))
            main.openGroupChat("A")
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            val second = main.openCall()
            assertNotSame(first, second)
            assertTrue(back.back())
            assertTrue(back.back())
            assertSame(first, main.activeChat().childStack.value.active.instance)
            assertTrue(push.isNotificationForChatMustBeShown("A"))
        }
    }

    @Test
    fun `notification cannot consume text waiting for recipient selection`() {
        withMain(MainComponent.Params.ShareText("shared")) { main, _ ->
            main.openGroupChat("A")
            val fromPush = main.activeGroup().getDiScope().get<GroupChatModel>()
            assertEquals("", fromPush.getCurrentMessageFlow().first())
            assertTrue(back.back())
            val chats = assertIs<MainComponent.Child.Chats>(main.childStack.value.active.instance)
            val list = assertIs<ChatsComponent.Child.ChatList>(
                chats.component.childStack.value.active.instance,
            )
            list.component.onGroupChatClicked("B")
            val model = main.activeGroup().getDiScope().get<GroupChatModel>()
            assertEquals("shared", model.getCurrentMessageFlow().first())
        }
    }

    @Test
    fun `chat info screens share a repository only within the same parent`() {
        withMain(MainComponent.Params.GroupChat("A")) { main, _ ->
            val first = main.openMembers()
            val repository = first.getDiScope().get<ChatInfoRepository>()
            val members = assertIs<ChatInfoComponent.Child.AddMember>(
                first.childStack.value.active.instance,
            ).component
            assertSame(repository, members.getDiScope().get<ChatInfoRepository>())

            members.onBackClicked()
            assertTrue(members.getDiScope().closed)
            val info = assertIs<ChatInfoComponent.Child.ChatInfoMain>(
                first.childStack.value.active.instance,
            ).component
            assertSame(repository, info.getDiScope().get<ChatInfoRepository>())

            main.openGroupChat("A")
            val second = main.openMembers()
            assertNotSame(repository, second.getDiScope().get<ChatInfoRepository>())
            second.onBackClicked()
            second.onBackClicked()
            assertTrue(second.getDiScope().closed)
            assertSame(repository, info.getDiScope().get<ChatInfoRepository>())
        }
    }

    private fun MainComponent.activeChat(): ChatComponent {
        return assertIs<MainComponent.Child.Chat>(childStack.value.active.instance).component
    }

    private fun MainComponent.activeGroup(): GroupChatComponent {
        val active = activeChat().childStack.value.active.instance
        return assertIs<ChatComponent.Child.GroupChat>(active).component
    }

    private fun MainComponent.openMembers(): ChatInfoComponent {
        activeGroup().onMoreClicked()
        val child = assertIs<MainComponent.Child.ChatInfo>(childStack.value.active.instance)
        val info = child.component
        val screen = assertIs<ChatInfoComponent.Child.ChatInfoMain>(
            info.childStack.value.active.instance,
        )
        screen.component.onAddMembersClicked()
        return info
    }

    private fun MainComponent.openCall(): ChatComponent.Child.Call {
        activeGroup().onCallClicked()
        val call = assertIs<ChatComponent.Child.Call>(activeChat().childStack.value.active.instance)
        val permission = assertIs<CallComponent.Child.Permissions>(
            call.component.childStack.value.active.instance,
        )
        permission.component.onPermissionsGranted()
        assertIs<CallComponent.Child.Main>(call.component.childStack.value.active.instance)
        return call
    }

    private fun withMain(
        params: MainComponent.Params,
        block: suspend (MainComponent, PushStorage) -> Unit,
    ) {
        val dispatcher = StandardTestDispatcher()
        val appScope = CoroutineScope(dispatcher)
        val overrides = module {
            single<CoroutineScope>(named(SCOPE_ID_APP)) { appScope }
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
        }
        val koin = startKoin {
            modules(commonAppDiModules + inMemoryDatabaseModule() + overrides)
        }.koin
        try {
            runBlocking(Dispatchers.Main) {
                val main = MainComponentImpl(
                    params = params,
                    componentContext = DefaultComponentContext(
                        lifecycle = lifecycle,
                        backHandler = back,
                    ),
                )
                lifecycle.resume()
                block(main, koin.get())
            }
        } finally {
            runOnUiThread { lifecycle.destroy() }
            appScope.cancel()
            stopKoin()
        }
    }
}

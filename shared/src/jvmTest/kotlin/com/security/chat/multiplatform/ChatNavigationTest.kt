package com.security.chat.multiplatform

import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import com.arkivanov.essenty.backhandler.BackDispatcher
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.destroy
import com.arkivanov.essenty.lifecycle.pause
import com.arkivanov.essenty.lifecycle.resume
import com.arkivanov.essenty.statekeeper.StateKeeperDispatcher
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
import com.security.chat.multiplatform.features.chat.domain.CommentsModel
import com.security.chat.multiplatform.features.chat.domain.GroupChatModel
import com.security.chat.multiplatform.features.chat_info.component.api.ChatInfoComponent
import com.security.chat.multiplatform.features.chat_info.domain.repository.ChatInfoRepository
import com.security.chat.multiplatform.features.chats.component.api.ChatListComponent
import com.security.chat.multiplatform.features.chats.component.api.ChatsComponent
import com.security.chat.multiplatform.features.chats.domain.ChatSelectionManager
import com.security.chat.multiplatform.features.chats.domain.ChatsModel
import com.security.chat.multiplatform.features.main.component.MainComponentImpl
import com.security.chat.multiplatform.features.main.component.api.MainComponent
import com.security.chat.multiplatform.features.push.data.storage.PushStorage
import com.security.chat.multiplatform.features.settings.domain.SettingsModel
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
import org.koin.core.scope.Scope
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalDecomposeApi::class)
class ChatNavigationTest {

    private val lifecycle = LifecycleRegistry()
    private val dispatcher = StandardTestDispatcher()
    private val back = BackDispatcher()
    private val stateKeeper = StateKeeperDispatcher()
    private lateinit var rootScope: Scope

    private val MainComponent.stack
        get() = checkNotNull(panels.value.details).instance.childStack.value

    private val MainComponent.list: ChatListComponent
        get() {
            val chats = panels.value.main.instance
            return assertIs<ChatsComponent.Child.ChatList>(
                chats.childStack.value.active.instance,
            ).component
        }

    @Test
    fun `comments have a separate draft and suppress notifications only for the active thread`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, push ->
            val parent = main.activeGroup()
            val model = parent.getDiScope().get<GroupChatModel>()
            model.setCurrentMessageText("parent draft")
            parent.onCommentsClicked("first")
            val chat = main.activeChat()
            assertNull(chat.params.initialSourceMessageId)
            val branch =
                assertIs<ChatComponent.Child.Comments>(chat.childStack.value.active.instance).component
            assertEquals("first", branch.sourceMessageId)
            val comments = branch.getDiScope().get<CommentsModel>()
            assertNull(branch.getDiScope().getOrNull<GroupChatModel>())
            assertNull(parent.getDiScope().getOrNull<CommentsModel>())
            assertTrue(push.isNotificationForChatMustBeShown("A"))
            assertFalse(push.isNotificationForChatMustBeShown("comments:A:first"))
            assertTrue(push.isNotificationForChatMustBeShown("comments:A:second"))
            comments.setCurrentMessageText("comment draft")
            main.openGroupChat("A", "other")
            assertTrue(push.isNotificationForChatMustBeShown("A"))
            assertTrue(push.isNotificationForChatMustBeShown("comments:A:first"))
            assertFalse(push.isNotificationForChatMustBeShown("comments:A:other"))
            chat.onBackClicked()
            assertSame(parent, main.activeGroup())
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            assertTrue(push.isNotificationForChatMustBeShown("comments:A:first"))
            main.openGroupChat("A", "second")
            assertEquals(
                "second",
                assertIs<ChatComponent.Child.Comments>(chat.childStack.value.active.instance).component.sourceMessageId,
            )
        }
    }

    @Test
    fun `notification starts directly in comments and back opens the chat`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = "root")) { main, push ->
            val chat = main.activeChat()
            assertEquals("root", chat.params.initialSourceMessageId)
            val comments =
                assertIs<ChatComponent.Child.Comments>(chat.childStack.value.active.instance)
            assertEquals("root", comments.component.sourceMessageId)
            assertTrue(push.isNotificationForChatMustBeShown("A"))
            chat.onBackClicked()
            assertEquals("A", main.activeGroup().chatId)
            assertFalse(push.isNotificationForChatMustBeShown("A"))
        }
    }

    @Test
    fun `notifications stack separate screens with one current draft per chat`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, push ->
            val first = main.activeGroup()
            val firstModel = first.getDiScope().get<GroupChatModel>()
            firstModel.setCurrentMessageText("first A")
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            main.openGroupChat("A")
            assertSame(first, main.activeGroup())
            assertEquals(1, main.stack.items.size)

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
            assertEquals("first A", thirdModel.getCurrentMessageFlow().first())
            thirdModel.setCurrentMessageText("second A")
            assertEquals(3, main.stack.items.size)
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
            assertEquals("second A", firstModel.getCurrentMessageFlow().first())
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            lifecycle.pause()
            assertTrue(push.isNotificationForChatMustBeShown("A"))
            lifecycle.resume()
            assertFalse(push.isNotificationForChatMustBeShown("A"))
            assertTrue(back.back())
            assertNull(main.panels.value.details)
            assertTrue(push.isNotificationForChatMustBeShown("A"))
        }
    }

    @Test
    fun `notification over chat info preserves both copies of the member screen`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, push ->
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
                main.stack.active.instance,
            )
            assertSame(first, restored.component)
            assertIs<ChatInfoComponent.Child.AddMember>(first.childStack.value.active.instance)
            assertTrue(push.isNotificationForChatMustBeShown("A"))
        }
    }

    @Test
    fun `notification over a call opens the conversation and back returns to the call`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, push ->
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
            assertNull(main.panels.value.details)
            main.list.onGroupChatClicked("B")
            val model = main.activeGroup().getDiScope().get<GroupChatModel>()
            dispatcher.scheduler.runCurrent()
            assertEquals("shared", model.getCurrentMessageFlow().first())
        }
    }

    @Test
    fun `chat info screens share a repository only within the same parent`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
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

    @Test
    fun `resizing keeps both components and the selected chat draft`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, push ->
            val list = main.list
            val first = main.activeGroup()
            val model = first.getDiScope().get<GroupChatModel>()
            model.setCurrentMessageText("draft")
            main.setPanelMode(ChildPanelsMode.DUAL)
            assertSame(list, main.list)
            assertSame(first, main.activeGroup())
            main.list.onGroupChatClicked("A")
            assertSame(first, main.activeGroup())
            assertFalse(push.isNotificationForChatMustBeShown("A"))

            main.setPanelMode(ChildPanelsMode.SINGLE)
            assertSame(list, main.list)
            assertSame(first, main.activeGroup())
            assertEquals("draft", model.getCurrentMessageFlow().first())
            assertTrue(back.back())
            assertNull(main.panels.value.details)
        }
    }

    @Test
    fun `selecting a different chat closes the call and replaces the conversation`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, push ->
            main.setPanelMode(ChildPanelsMode.DUAL)
            val first = main.activeGroup()
            val call = main.openCall().component
            val session = assertIs<CallComponent.Child.Main>(
                call.childStack.value.active.instance,
            ).component

            main.list.onGroupChatClicked("B")
            assertTrue(session.getDiScope().closed)
            assertTrue(call.getDiScope().closed)
            assertTrue(first.getDiScope().closed)
            assertEquals("B", main.activeGroup().chatId)
            assertEquals(1, main.stack.items.size)
            assertTrue(push.isNotificationForChatMustBeShown("A"))
            assertFalse(push.isNotificationForChatMustBeShown("B"))
        }
    }

    @Test
    fun `switching from member selection replaces the chat and its information`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            main.setPanelMode(ChildPanelsMode.DUAL)
            val first = main.activeGroup()
            val info = main.openMembers()
            main.list.onGroupChatClicked("B")
            assertTrue(first.getDiScope().closed)
            assertTrue(info.getDiScope().closed)
            assertEquals("B", main.activeGroup().chatId)
            assertEquals(1, main.stack.items.size)
        }
    }

    @Test
    fun `notification above settings preserves settings and the previous chat`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            val first = main.activeGroup()
            main.list.onSettingsClicked()
            val settings = assertIs<MainComponent.Child.Settings>(main.stack.active.instance)
            main.openGroupChat("B")
            assertEquals("B", main.activeGroup().chatId)
            assertTrue(back.back())
            assertSame(settings, main.stack.active.instance)
            assertTrue(back.back())
            assertSame(first, main.activeGroup())
        }
    }

    @Test
    fun `creating a chat from the list opens it without retaining the creation form`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            main.list.onAddClicked()
            val add = assertIs<MainComponent.Child.AddChat>(main.stack.active.instance)
            add.component.onGroupChatCreated("B")
            assertTrue(add.component.getDiScope().closed)
            assertEquals("B", main.activeGroup().chatId)
            assertEquals(1, main.stack.items.size)
        }
    }

    @Test
    fun `a notification for another chat closes the call but retains its conversation`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            main.setPanelMode(ChildPanelsMode.DUAL)
            val first = main.activeGroup()
            val call = main.openCall().component
            main.openGroupChat("B")
            assertTrue(call.getDiScope().closed)
            assertEquals("B", main.activeGroup().chatId)
            assertTrue(back.back())
            assertSame(first, main.activeGroup())
        }
    }

    @Test
    fun `selecting the previous chat after a notification restores its draft`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            main.setPanelMode(ChildPanelsMode.DUAL)
            val first = main.activeGroup()
            first.getDiScope().get<GroupChatModel>().setCurrentMessageText("draft")
            main.openGroupChat("B")
            val second = main.activeGroup()
            main.list.onGroupChatClicked("A")
            assertTrue(second.getDiScope().closed)
            assertSame(first, main.activeGroup())
            assertEquals(1, main.stack.items.size)
            val model = main.activeGroup().getDiScope().get<GroupChatModel>()
            assertEquals("draft", model.getCurrentMessageFlow().first())
        }
    }

    @Test
    fun `chat selection follows the active conversation and clears when the panel closes`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            val manager = main.list.getDiScope().get<ChatSelectionManager>()
            val chatsScope = main.panels.value.main.instance.getDiScope()
            assertSame(manager, chatsScope.get<ChatSelectionManager>())
            val selection = manager.selectedChatId
            assertEquals("A", selection.value)

            main.setPanelMode(ChildPanelsMode.DUAL)
            main.openMembers()
            assertEquals("A", selection.value)
            main.list.onGroupChatClicked("B")
            assertEquals("B", selection.value)
            main.openCall()
            assertEquals("B", selection.value)
            main.openGroupChat("C")
            assertEquals("C", selection.value)
            assertTrue(back.back())
            assertEquals("B", selection.value)

            main.list.onSettingsClicked()
            assertNull(selection.value)
            assertTrue(back.back())
            assertEquals("B", selection.value)
            main.setPanelMode(ChildPanelsMode.SINGLE)
            assertTrue(back.back())
            assertNull(selection.value)
            main.list.onGroupChatClicked("D")
            assertEquals("D", selection.value)
        }
    }

    @Test
    fun `both panels inherit main dependencies and keep their own models private`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            val mainScope = main.getDiScope()
            val listScope = main.list.getDiScope()
            val detailsScope = checkNotNull(main.panels.value.details).instance.getDiScope()
            val groupScope = main.activeGroup().getDiScope()
            val selection = mainScope.get<ChatSelectionManager>()

            assertSame(selection, listScope.get<ChatSelectionManager>())
            assertSame(selection, groupScope.get<ChatSelectionManager>())
            assertNull(rootScope.getOrNull<ChatSelectionManager>())
            assertNull(groupScope.getOrNull<ChatsModel>())
            assertNull(listScope.getOrNull<GroupChatModel>())

            main.list.onSettingsClicked()
            val settings = assertIs<MainComponent.Child.Settings>(main.stack.active.instance)
            val settingsScope = settings.component.getDiScope()
            settingsScope.get<SettingsModel>()
            assertNull(groupScope.getOrNull<SettingsModel>())
            assertNull(listScope.getOrNull<SettingsModel>())
            main.onBackClicked()
            assertTrue(settingsScope.closed)
            assertFalse(groupScope.closed)

            main.onBackClicked()
            assertTrue(groupScope.closed)
            assertTrue(detailsScope.closed)
            assertFalse(mainScope.closed)
            assertSame(selection, listScope.get<ChatSelectionManager>())
        }
    }

    @Test
    fun `restored navigation derives its own selection from the saved stack`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            main.openGroupChat("B")
            val selection = main.list.getDiScope().get<ChatSelectionManager>().selectedChatId
            val restoredLifecycle = LifecycleRegistry()
            try {
                val restored = MainComponentImpl(
                    parentScope = rootScope,
                    componentContext = DefaultComponentContext(
                        lifecycle = restoredLifecycle,
                        stateKeeper = StateKeeperDispatcher(stateKeeper.save()),
                    ),
                )
                restoredLifecycle.resume()
                val manager = restored.list.getDiScope().get<ChatSelectionManager>()
                assertNotSame(main.getDiScope().get<ChatSelectionManager>(), manager)
                assertEquals("B", manager.selectedChatId.value)
                restored.onBackClicked()
                assertEquals("A", manager.selectedChatId.value)
                assertEquals("B", selection.value)
            } finally {
                restoredLifecycle.destroy()
            }
            main.openGroupChat("C")
            assertEquals("C", selection.value)
        }
    }

    @Test
    fun `sharing appends to a draft only once across navigation restoration`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            main.activeGroup().getDiScope().get<GroupChatModel>().setCurrentMessageText("draft")
            main.handleSendText("shared")
            main.list.onGroupChatClicked("A")
            val model = main.activeGroup().getDiScope().get<GroupChatModel>()
            dispatcher.scheduler.runCurrent()
            assertEquals("draft\nshared", model.getCurrentMessageFlow().first())

            val restoredLifecycle = LifecycleRegistry()
            try {
                val restored = MainComponentImpl(
                    parentScope = rootScope,
                    componentContext = DefaultComponentContext(
                        lifecycle = restoredLifecycle,
                        stateKeeper = StateKeeperDispatcher(stateKeeper.save()),
                    ),
                )
                restoredLifecycle.resume()
                val copy = restored.activeGroup().getDiScope().get<GroupChatModel>()
                dispatcher.scheduler.runCurrent()
                assertEquals("draft\nshared", copy.getCurrentMessageFlow().first())
            } finally {
                restoredLifecycle.destroy()
            }
        }
    }

    @Test
    fun `closing and reopening the last chat restores its draft without advancing time`() {
        withMain(MainComponent.Params.GroupChat("A", sourceMessageId = null)) { main, _ ->
            val model = main.activeGroup().getDiScope().get<GroupChatModel>()
            model.setCurrentMessageText("quick edit")
            assertTrue(back.back())
            dispatcher.scheduler.runCurrent()

            main.list.onGroupChatClicked("A")
            val copy = main.activeGroup().getDiScope().get<GroupChatModel>()
            assertNotSame(model, copy)
            dispatcher.scheduler.runCurrent()
            assertEquals("quick edit", copy.getCurrentMessageFlow().first())
        }
    }

    private fun MainComponent.activeChat(): ChatComponent {
        return assertIs<MainComponent.Child.Chat>(stack.active.instance).component
    }

    private fun MainComponent.activeGroup(): GroupChatComponent {
        val active = activeChat().childStack.value.active.instance
        return assertIs<ChatComponent.Child.GroupChat>(active).component
    }

    private fun MainComponent.openMembers(): ChatInfoComponent {
        activeGroup().onMoreClicked()
        val child = assertIs<MainComponent.Child.ChatInfo>(stack.active.instance)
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
        val appScope = CoroutineScope(dispatcher)
        val overrides = module {
            single<CoroutineScope>(named(SCOPE_ID_APP)) { appScope }
            single<EncryptedSettings> { MemorySettings().apply { putString("KEY_USER_ID", "me") } }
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
        rootScope = koin.createScope("test-root", named("test-root"))
        try {
            runBlocking(Dispatchers.Main) {
                val main = MainComponentImpl(
                    params = params,
                    parentScope = rootScope,
                    componentContext = DefaultComponentContext(
                        lifecycle = lifecycle,
                        stateKeeper = stateKeeper,
                        backHandler = back,
                    ),
                )
                lifecycle.resume()
                block(main, koin.get())
            }
        } finally {
            runOnUiThread { lifecycle.destroy() }
            rootScope.close()
            appScope.cancel()
            stopKoin()
        }
    }
}

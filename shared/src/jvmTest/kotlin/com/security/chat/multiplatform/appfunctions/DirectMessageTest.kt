package com.security.chat.multiplatform.appfunctions

import com.security.chat.multiplatform.common.background.work.BackgroundWorkManager
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.settings.EncryptedSettings
import com.security.chat.multiplatform.di.commonAppDiModules
import com.security.chat.multiplatform.fake.MemorySettings
import com.security.chat.multiplatform.fake.inMemoryDatabaseModule
import com.security.chat.multiplatform.features.chat.data.DirectMessageSender
import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.Status
import com.security.chat.multiplatform.features.chats.data.storage.ChatsStorage
import com.security.chat.multiplatform.features.chats.data.storage.entity.ChatSM
import com.security.chat.multiplatform.features.user.data.storage.UserStorage
import com.security.chat.multiplatform.features.users.data.storage.UsersStorage
import com.security.chat.multiplatform.features.users.data.storage.entity.UserSM
import dev.mokkery.answering.returns
import dev.mokkery.every
import dev.mokkery.matcher.any
import dev.mokkery.mock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.Test
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DirectMessageTest {
    private lateinit var sender: DirectMessageSender
    private lateinit var account: UserStorage
    private lateinit var chats: ChatsStorage
    private lateinit var users: UsersStorage
    private lateinit var messages: ChatStorage
    private val direct = ChatSM.GroupChat(id = "direct", authorId = "me", members = listOf("alex"))
    private val group = direct.copy(id = "group", members = listOf("alex", "other"))
    private val text = "  Привет!\nДо встречи 👋"

    @Test
    fun `only explicit confirmation queues a single message in the direct chat`() {
        withChats {
            chats.saveChats(listOf(group, direct))
            val request = assertNotNull(sender.prepare(" Alex ", text))
            val model = ConfirmMessageViewModel(sender, request)
            runCurrent()
            assertEquals(ConfirmationStatus.Ready, model.status)
            assertTrue(messages.getUnsentMessages("me").isEmpty())
            model.confirm()
            model.confirm()
            runCurrent()
            assertEquals(ConfirmationStatus.Queued, model.status)
            val saved = assertIs<MessageSM.Text>(messages.getUnsentMessages("me").single())
            assertEquals("direct", saved.chatId)
            assertEquals("me", saved.authorId)
            assertEquals(text, saved.text)
            assertNull(saved.replyToMessageId)
            assertEquals(setOf("me", "alex"), saved.recipients.map { it.userId }.toSet())
            assertTrue(saved.recipients.all { it.status == Status.Created })
        }
    }

    @Test
    fun `recipient may own the chat but both users must be its only participants`() {
        withChats {
            val incoming = direct.copy(authorId = "alex", members = listOf("me"))
            chats.saveChat(incoming)
            val request = assertNotNull(sender.prepare("Alex", text))
            val model = ConfirmMessageViewModel(sender, request)
            runCurrent()
            assertEquals(ConfirmationStatus.Ready, model.status)
            chats.saveChat(incoming.copy(members = listOf("me", "other")))
            model.confirm()
            runCurrent()
            assertEquals(ConfirmationStatus.Failed, model.status)
            assertNull(sender.prepare("Alex", text))
            assertTrue(messages.getUnsentMessages("me").isEmpty())
        }
    }

    @Test
    fun `known user without a direct chat cannot be messaged or create a chat`() {
        withChats {
            assertNull(sender.prepare("Alex", text))
            chats.saveChats(
                listOf(
                    group,
                    direct.copy(id = "foreign", authorId = "other"),
                    group.copy(
                        id = "third-party",
                        authorId = "other",
                        members = listOf("me", "alex"),
                    ),
                ),
            )
            assertNull(sender.prepare("Alex", text))
            assertTrue(messages.getUnsentMessages("me").isEmpty())
        }
    }

    @Test
    fun `blank input self unknown usernames and ambiguous matches are rejected`() {
        withChats {
            chats.saveChat(direct)
            assertNull(sender.prepare(" ", text))
            assertNull(sender.prepare("Alex", " \n"))
            assertNull(sender.prepare("Al", text))
            assertNull(sender.prepare("alex", text))
            assertNull(sender.prepare("Me", text))
            chats.saveChat(direct.copy(id = "duplicate"))
            assertNull(sender.prepare("Alex", text))
            chats.saveChats(listOf(direct))
            users.saveUser(UserSM(id = "other", name = "Alex", publicKey = "other-key"))
            assertNull(sender.prepare("Alex", text))
        }
    }

    @Test
    fun `a stale confirmation cannot switch chat or sender`() {
        withChats {
            chats.saveChat(direct)
            val request = assertNotNull(sender.prepare("Alex", text))
            chats.saveChats(listOf(direct.copy(id = "replacement")))
            assertFalse(sender.sendConfirmed(request))
            chats.saveChats(listOf(direct))
            account.saveUserId("other")
            val model = ConfirmMessageViewModel(sender, request)
            runCurrent()
            assertEquals(ConfirmationStatus.Failed, model.status)
            assertFalse(sender.sendConfirmed(request))
            account.clearAll()
            assertNull(sender.prepare("Alex", text))
            account.saveUserId("me")
            assertNull(sender.prepare("Alex", text))
            assertTrue(messages.getUnsentMessages("me").isEmpty())
            assertTrue(messages.getUnsentMessages("other").isEmpty())
        }
    }

    @Test
    fun `removed participants cannot receive a message after a chat refresh`() {
        withChats {
            chats.saveChat(direct)
            val request = assertNotNull(sender.prepare("Alex", text))
            val empty = direct.copy(members = emptyList())
            chats.saveChat(empty)
            assertFalse(sender.sendConfirmed(request))
            chats.saveChat(direct)
            assertNotNull(sender.prepare("Alex", text))
            chats.saveChats(listOf(empty))
            assertFalse(sender.sendConfirmed(request))
            assertTrue(messages.getUnsentMessages("me").isEmpty())
        }
    }

    private fun withChats(block: suspend TestScope.() -> Unit) {
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            val overrides = module {
                single<EncryptedSettings> { MemorySettings() }
                single<DispatcherProviderInterface> {
                    object : DispatcherProviderInterface {
                        override val Default = dispatcher
                        override val IO = dispatcher
                        override val Unconfined = dispatcher
                        override val Main = Dispatchers.Main
                    }
                }
                single<BackgroundWorkManager> {
                    mock {
                        every {
                            enqueueOneShot(
                                key = any(),
                                worker = any(),
                                requiresInternet = any(),
                                type = any(),
                                policy = any(),
                                priority = any(),
                                input = any(),
                            )
                        } returns CompletableDeferred(Unit)
                    }
                }
            }
            val app = koinApplication {
                modules(commonAppDiModules + inMemoryDatabaseModule() + overrides)
            }
            Dispatchers.setMain(dispatcher)
            try {
                sender = app.koin.get()
                account = app.koin.get()
                chats = app.koin.get()
                users = app.koin.get()
                messages = app.koin.get()
                account.saveUserId("me")
                account.saveOnboardingPassed()
                users.saveUser(UserSM(id = "me", name = "Me", publicKey = "own-key"))
                users.saveUser(UserSM(id = "alex", name = "Alex", publicKey = "peer-key"))
                block()
            } finally {
                Dispatchers.resetMain()
                app.close()
            }
        }
    }
}

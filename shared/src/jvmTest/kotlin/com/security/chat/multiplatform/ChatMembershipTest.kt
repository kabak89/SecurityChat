package com.security.chat.multiplatform

import com.security.chat.multiplatform.common.core.component.SCOPE_ID_APP
import com.security.chat.multiplatform.common.core.files.FileManager
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.settings.EncryptedSettings
import com.security.chat.multiplatform.common.settings.PublicSettings
import com.security.chat.multiplatform.di.commonAppDiModules
import com.security.chat.multiplatform.fake.MemorySettings
import com.security.chat.multiplatform.fake.inMemoryDatabaseModule
import com.security.chat.multiplatform.features.chat.data.common.ChatDataHelper
import com.security.chat.multiplatform.features.chat.data.common.OutgoingMessageScheduler
import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageRecipientSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.Status
import com.security.chat.multiplatform.features.chats.data.common.ChatsDataHelper
import com.security.chat.multiplatform.features.chats.data.network.ChatsNetworkManager
import com.security.chat.multiplatform.features.chats.data.network.entity.ChatInfoNM
import com.security.chat.multiplatform.features.chats.data.network.entity.UserChatsNM
import com.security.chat.multiplatform.features.push.domain.PushRepository
import com.security.chat.multiplatform.features.users.data.common.UsersDataHelper
import com.security.chat.multiplatform.features.users.data.common.entity.UserInfo
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.mock
import dev.mokkery.verifySuspend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.koin.core.Koin
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChatMembershipTest {
    private val network = mock<ChatsNetworkManager>()
    private val joined = UserChatsNM(
        groupChats = listOf(
            ChatInfoNM(
                id = "chat",
                authorId = "owner",
                participantIds = listOf("me"),
                membershipVersion = 0L,
            ),
        ),
        removedGroupChatIds = emptyList(),
    )
    private val removed =
        UserChatsNM(groupChats = emptyList(), removedGroupChatIds = listOf("chat"))
    private val pending = MessageSM.Text(
        sourceMessageId = null,
        sourceAuthorId = null,
        id = "pending",
        chatId = "chat",
        recipients = listOf(MessageRecipientSM("owner", Status.Created)),
        authorId = "me",
        timestamp = 1,
        text = "pending",
        replyToMessageId = null,
    )
    private val photo = MessageSM.Image(
        id = "image",
        chatId = "chat",
        recipients = pending.recipients,
        authorId = "me",
        timestamp = 2,
        fileId = "photo",
        key = "key",
        isDownloaded = true,
        replyToMessageId = "sent",
    )
    private val files = mock<FileManager> {
        everySuspend { getImagesDirectoryPath() } returns "images"
        everySuspend { getDataDirectoryPath(FileManager.ENCRYPTED_IMAGES_FOLDER) } returns "encrypted"
        everySuspend { deleteFile("images/photo") } returns Unit
        everySuspend { deleteFile("encrypted/photo") } returns Unit
    }

    @Test
    fun `removal clears pending text and images before readmission and preserves delivered history`() {
        runTest {
            withMembership { koin ->
                val chats = koin.get<ChatsDataHelper>()
                val storage = koin.get<ChatStorage>()
                everySuspend { network.getChats() } returns joined
                chats.refreshChats()
                val delivered = pending.copy(
                    id = "sent",
                    recipients = listOf(MessageRecipientSM("owner", Status.Sent)),
                )
                val incoming = pending.copy(
                    id = "incoming",
                    authorId = "owner",
                    recipients = listOf(MessageRecipientSM("me", Status.ReceivedByReceiver)),
                )
                val other = pending.copy(id = "other", chatId = "other")
                val partial = delivered.copy(
                    id = "partial",
                    recipients = delivered.recipients + MessageRecipientSM("me", Status.Created),
                )
                storage.saveMessages(listOf(pending, delivered, incoming, other, photo, partial))

                everySuspend { network.getChats() } returns removed
                chats.refreshChats()
                assertEquals(true, chats.getChatInfo("chat")?.isReadOnly)
                assertNull(storage.getMessage("chat", "pending"))
                assertNull(storage.getMessage("chat", "image"))
                assertEquals(delivered, storage.getMessage("chat", "sent"))
                assertEquals(incoming, storage.getMessage("chat", "incoming"))
                assertEquals(delivered.copy(id = "partial"), storage.getMessage("chat", "partial"))
                assertEquals(listOf(other), storage.getUnsentMessages("me"))
                verifySuspend { files.deleteFile("images/photo") }
                verifySuspend { files.deleteFile("encrypted/photo") }

                everySuspend { network.getChats() } returns joined
                chats.refreshChats()
                assertEquals(false, chats.getChatInfo("chat")?.isReadOnly)
                assertEquals(listOf(other), storage.getUnsentMessages("me"))
            }
        }
    }

    @Test
    fun `a removal missed offline clears the old queue only once on readmission`() {
        runTest {
            withMembership { koin ->
                val chats = koin.get<ChatsDataHelper>()
                val storage = koin.get<ChatStorage>()
                everySuspend { network.getChats() } returns joined
                chats.refreshChats()
                storage.saveMessage(pending)
                chats.refreshChats()
                assertEquals(listOf(pending), storage.getUnsentMessages("me"))

                val returned = joined.groupChats.single().copy(membershipVersion = 2L)
                everySuspend { network.getChats() } returns joined.copy(groupChats = listOf(returned))
                chats.refreshChats()
                assertNull(storage.getMessage("chat", "pending"))
                assertEquals(false, chats.getChatInfo("chat")?.isReadOnly)
                val after = pending.copy(id = "after")
                storage.saveMessage(after)
                koin.get<OutgoingMessageScheduler>().saveAndSchedule(
                    message = pending.copy(id = "late"),
                    membershipVersion = 0L,
                )
                assertNull(storage.getMessage("chat", "late"))
                chats.refreshChats()
                assertEquals(listOf(after), storage.getUnsentMessages("me"))
            }
        }
    }

    @Test
    fun `refreshing one chat after a missed removal discards the queue and late image files`() {
        runTest {
            withMembership { koin ->
                val chats = koin.get<ChatsDataHelper>()
                val storage = koin.get<ChatStorage>()
                everySuspend { network.getChats() } returns joined
                chats.refreshChats()
                storage.saveMessage(pending)
                everySuspend { network.getChatInfo("chat") } returns joined.groupChats.single()
                    .copy(
                        membershipVersion = 1L,
                    )
                chats.fetchChatInfo("chat")
                assertNull(storage.getMessage("chat", "pending"))
                koin.get<OutgoingMessageScheduler>()
                    .saveAndSchedule(message = photo, membershipVersion = 0L)
                assertNull(storage.getMessage("chat", "image"))
                verifySuspend { files.deleteFile("images/photo") }
                verifySuspend { files.deleteFile("encrypted/photo") }
            }
        }
    }

    @Test
    fun `first push after readmission refreshes access and a stale push stays hidden`() {
        runTest {
            val payloads = mock<ChatDataHelper> {
                everySuspend { discardUnsent("me", setOf("chat")) } returns Unit
                everySuspend { processPushPayload("new", "chat") } returns listOf("hello")
            }
            withMembership(payloads) { koin ->
                val chats = koin.get<ChatsDataHelper>()
                val push = koin.get<PushRepository>()
                everySuspend { network.getChats() } returns joined
                chats.refreshChats()
                everySuspend { network.getChats() } returns removed
                chats.refreshChats()
                assertEquals(emptyList(), push.processNewMessages("stale", "chat").messages)
                assertEquals(true, chats.getChatInfo("chat")?.isReadOnly)

                everySuspend { network.getChats() } returns joined
                val notification = push.processNewMessages("new", "chat")
                assertEquals("Owner", notification.title)
                assertEquals(listOf("hello"), notification.messages)
                assertEquals(false, chats.getChatInfo("chat")?.isReadOnly)
            }
        }
    }

    private suspend fun TestScope.withMembership(
        payloads: ChatDataHelper? = null,
        block: suspend (Koin) -> Unit,
    ) {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = CoroutineScope(dispatcher)
        val overrides = module {
            single<CoroutineScope>(named(SCOPE_ID_APP)) { appScope }
            single<EncryptedSettings> { MemorySettings().apply { putString("KEY_USER_ID", "me") } }
            single<PublicSettings> { MemorySettings() }
            single<FileManager> { files }
            single<ChatsNetworkManager> { network }
            if (payloads != null) single<ChatDataHelper> { payloads }
            single<UsersDataHelper> {
                mock {
                    everySuspend { getOrFetchUser("owner") } returns UserInfo(
                        id = "owner",
                        username = "Owner",
                    )
                }
            }
            single<DispatcherProviderInterface> {
                object : DispatcherProviderInterface {
                    override val Default = dispatcher
                    override val IO = dispatcher
                    override val Unconfined = dispatcher
                    override val Main = Dispatchers.Main
                }
            }
        }
        val app = koinApplication {
            modules(commonAppDiModules + inMemoryDatabaseModule() + overrides)
        }
        try {
            block(app.koin)
        } finally {
            appScope.cancel()
            app.close()
        }
    }
}

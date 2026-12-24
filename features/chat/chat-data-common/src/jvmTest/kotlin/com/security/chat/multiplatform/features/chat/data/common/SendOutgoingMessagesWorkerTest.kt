package com.security.chat.multiplatform.features.chat.data.common

import com.security.chat.multiplatform.common.core.error.NetworkError
import com.security.chat.multiplatform.features.chat.data.network.ChatNetworkManager
import com.security.chat.multiplatform.features.chat.data.network.entity.network.BaseMessageRequest
import com.security.chat.multiplatform.features.chat.data.network.entity.network.TextMessageRequest
import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageRecipientSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.Status
import com.security.chat.multiplatform.features.chats.data.storage.entity.ChatSM
import com.security.chat.multiplatform.features.users.data.storage.entity.UserSM
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SendOutgoingMessagesWorkerTest {

    @Test
    fun `a failed send stays queued until another run and does not block other chats`() = runTest {
        val pending = listOf(
            message(id = "first", chatId = "chat-a"),
            message(id = "next", chatId = "chat-b"),
        )
            .associateByTo(linkedMapOf()) { it.id }
        val attempts = mutableListOf<String>()
        val storage = stub<ChatStorage> { name, args ->
            when (name) {
                "migrateMessageStatuses" -> Unit
                "getUnsentMessages" -> pending.values.toList()
                "getMessage" -> pending[args[1]]
                "isMessageDeletionPending" -> false
                "markMessageSent" -> {
                    pending.remove(args[0])
                    Unit
                }

                else -> error("Unexpected storage call: $name")
            }
        }
        val worker = worker(storage) { request ->
            attempts += request.id
            if (attempts.size == 1) throw NetworkError(statusCode = 503)
        }

        worker.run(mapOf(OUTGOING_MESSAGES_USER_ID to "different-user"))
        assertEquals(emptyList(), attempts)

        worker.run(mapOf(OUTGOING_MESSAGES_USER_ID to "me"))
        assertEquals(listOf("first", "next"), attempts)
        assertEquals(listOf("first"), pending.keys.toList())

        worker.run(mapOf(OUTGOING_MESSAGES_USER_ID to "me"))
        assertEquals(listOf("first", "next", "first"), attempts)
        assertEquals(emptyList(), pending.keys.toList())
    }

    @Test
    fun `deletion queued after reading the batch prevents that send`() = runTest {
        val toDelete = message(id = "to-delete", chatId = "chat-a")
        val other = message(id = "next", chatId = "chat-b")
        val attempts = mutableListOf<String>()
        val markedSent = mutableListOf<String>()
        val sendDeleteMutex = Mutex(locked = true)
        var batchRead = false
        var deletionPending = false
        val storage = stub<ChatStorage> { name, args ->
            when (name) {
                "migrateMessageStatuses" -> Unit
                "getUnsentMessages" -> {
                    batchRead = true
                    listOf(toDelete, other)
                }

                "isMessageDeletionPending" -> {
                    assertEquals("me", args[2])
                    deletionPending && args[0] == toDelete.chatId && args[1] == toDelete.id
                }

                "getMessage" -> listOf(toDelete, other).single { it.id == args[1] }
                "markMessageSent" -> {
                    markedSent += args[0] as String
                    Unit
                }

                else -> error("Unexpected storage call: $name")
            }
        }
        val worker = worker(storage = storage, sendDeleteMutex = sendDeleteMutex) {
            attempts += it.id
        }

        val send = launch { worker.run(mapOf(OUTGOING_MESSAGES_USER_ID to "me")) }
        runCurrent()
        assertTrue(batchRead)
        deletionPending = true
        sendDeleteMutex.unlock()
        send.join()

        assertEquals(listOf(other.id), attempts)
        assertEquals(listOf(other.id), markedSent)
    }

    @Test
    fun `outbox discards read only chats and excludes removed recipients`() {
        runTest {
            val pending = listOf("closed", "forbidden", "active").map { id ->
                message(id, id).copy(
                    recipients = listOf("peer", "former").map {
                        MessageRecipientSM(
                            userId = it,
                            status = Status.Created,
                        )
                    },
                )
            }
            val storage = stub<ChatStorage> { name, args ->
                when (name) {
                    "migrateMessageStatuses", "markMessageSent" -> Unit
                    "getUnsentMessages" -> pending
                    "isMessageDeletionPending" -> false
                    "getMessage" -> pending.single { it.id == args[1] }
                    else -> error(name)
                }
            }
            val sent = mutableListOf<BaseMessageRequest>()
            val discarded = mutableListOf<String>()
            val worker = worker(storage = storage, onDiscard = { discarded += it }) {
                if (it.chatId == "forbidden") throw NetworkError(statusCode = 403)
                sent += it
            }
            worker.run(mapOf(OUTGOING_MESSAGES_USER_ID to "me"))
            assertEquals(listOf("closed", "forbidden"), discarded)
            assertEquals("active", sent.single().chatId)
            assertEquals(3L, sent.single().membershipVersion)
            assertEquals(listOf("peer"), sent.single().recipients.map { it.recipientId })
        }
    }

    @Test
    fun `comment waits for its source to be sent and preserves the link on retry`() = runTest {
        val source = message(id = "z", chatId = "chat")
        val comment = message(id = "a", chatId = "chat").copy(
            sourceMessageId = source.id,
            sourceAuthorId = source.authorId,
        )
        val messages = listOf(comment, source).associateByTo(linkedMapOf()) { it.id }
        val attempts = mutableListOf<Pair<String, String?>>()
        val storage = stub<ChatStorage> { name, args ->
            when (name) {
                "migrateMessageStatuses" -> Unit
                "getUnsentMessages" -> messages.values.filter { item ->
                    item.recipients.any { it.status == Status.Created }
                }

                "getMessage" -> messages[args[1]]
                "isMessageDeletionPending" -> false
                "markMessageSent" -> {
                    val item = messages.getValue(args[0] as String)
                    messages[item.id] =
                        item.copy(recipients = item.recipients.map { it.copy(status = Status.Sent) })
                }

                else -> error("Unexpected storage call: $name")
            }
        }
        val worker = worker(storage) { request ->
            attempts += request.id to (request as TextMessageRequest).sourceMessageId
            if (attempts.size == 1) throw NetworkError(statusCode = 503)
        }

        worker.run(mapOf(OUTGOING_MESSAGES_USER_ID to "me"))
        assertEquals(listOf<Pair<String, String?>>(source.id to null), attempts)
        worker.run(mapOf(OUTGOING_MESSAGES_USER_ID to "me"))
        assertEquals(
            listOf(source.id to null, source.id to null, comment.id to source.id),
            attempts,
        )
    }

    @Test
    fun `terminal comment rejection removes only that comment without retrying`() = runTest {
        val root = message("root", "chat").copy(authorId = "peer")
        val comment =
            message("child", "chat").copy(sourceMessageId = root.id, sourceAuthorId = root.authorId)
        val pending = mutableMapOf(comment.id to comment, "other" to message("other", "chat"))
        val attempts = mutableListOf<String>()
        val storage = stub<ChatStorage> { method, args ->
            when (method) {
                "migrateMessageStatuses" -> Unit
                "getUnsentMessages" -> pending.values.toList()
                "getMessage" -> if (args[1] == root.id) root else pending[args[1]]
                "isMessageDeletionPending" -> false
                "markMessageSent" -> {
                    pending.remove(args[0])
                    Unit
                }

                else -> error(method)
            }
        }
        val worker = worker(
            storage = storage,
            onDelete = { id ->
                assertEquals(comment.id, id)
                pending.remove(id)
            },
            onSend = { request ->
                attempts += request.id
                if (request.id == comment.id) throw NetworkError(statusCode = 410)
            },
        )
        repeat(2) { worker.run(mapOf(OUTGOING_MESSAGES_USER_ID to "me")) }
        assertEquals(listOf("other", comment.id), attempts)
        assertTrue(pending.isEmpty())
    }

    @Test
    fun `both transports wait for a local source and skip threads pending deletion`() = runTest {
        var source = message("root", "chat")
        val comment = message("child", "chat").copy(
            sourceMessageId = source.id,
            sourceAuthorId = source.authorId,
        )
        var deleting = false
        val storage = stub<ChatStorage> { method, args ->
            when (method) {
                "getMessage" -> source
                "isMessageDeletionPending" -> {
                    assertEquals(source.id, args[1])
                    deleting
                }

                else -> error(method)
            }
        }
        assertFalse(storage.canSendComment(comment))
        source = source.copy(recipients = source.recipients.map { it.copy(status = Status.Sent) })
        assertTrue(storage.canSendComment(comment))
        deleting = true
        assertFalse(storage.canSendComment(comment))
    }

    @Test
    fun `socket notification groups only freshly inserted incoming messages by feed`() = runTest {
        val calls = mutableListOf<Pair<String, String?>>()
        val notifier = IncomingMessageNotifier { chatId, source -> calls += chatId to source }
        val first = message("first", "chat").copy(
            authorId = "peer",
            sourceMessageId = "a",
            sourceAuthorId = "me",
        )
        val second = first.copy(id = "second")
        val other = first.copy(id = "other", sourceMessageId = "b")
        notifier.notifyInserted(listOf(first, second, other, message("own", "chat")), "me")
        notifier.notifyInserted(emptyList(), "me")
        assertEquals(listOf<Pair<String, String?>>("chat" to "a", "chat" to "b"), calls)
    }

    private fun worker(
        storage: ChatStorage,
        sendDeleteMutex: Mutex = Mutex(),
        onDiscard: (String) -> Unit = { error("Unexpected removal") },
        onDelete: (String) -> Unit = { error("Unexpected deletion") },
        onSend: (BaseMessageRequest) -> Unit,
    ): SendOutgoingMessagesWorker {
        val unused = stub<ChatNetworkManager> { name, _ -> error("Unexpected network call: $name") }
        return SendOutgoingMessagesWorker(
            chatStorage = storage,
            chatsStorage = stub { name, args ->
                check(name == "getChat")
                ChatSM.GroupChat(
                    id = args[0] as String,
                    authorId = "me",
                    members = listOf("peer"),
                    isReadOnly = args[0] == "closed",
                    membershipVersion = 3L,
                )
            },
            userStorage = stub { name, _ ->
                check(name == "getUserId")
                "me"
            },
            usersStorage = stub { name, _ ->
                check(name == "getUser")
                UserSM(id = "peer", publicKey = "public", name = "Peer")
            },
            usersNetworkManager = stub { name, _ -> error("Unexpected users network call: $name") },
            chatNetworkManager = object : ChatNetworkManager by unused {
                override suspend fun sendMessage(message: BaseMessageRequest): List<String>? {
                    onSend(message)
                    return null
                }
            },
            chatDataHelper = stub { name, args ->
                when (name) {
                    "deleteMessage" -> onDelete(args[1] as String)
                    "discardUnsent" -> {
                        assertEquals("me", args[0])
                        onDiscard((args[1] as Set<*>).single() as String)
                    }

                    "getOneTimeEncryptionKey", "encryptKey", "encryptText" -> "encrypted"
                    else -> error("Unexpected encryption call: $name")
                }
            },
            fileManager = stub { name, _ -> error("Unexpected file call: $name") },
            scheduler = stub { name, _ ->
                check(name == "getSendDeleteMutex")
                sendDeleteMutex
            },
        )
    }

    private fun message(id: String, chatId: String): MessageSM.Text {
        return MessageSM.Text(
            sourceMessageId = null,
            sourceAuthorId = null,
            id = id,
            chatId = chatId,
            recipients = listOf(MessageRecipientSM(userId = "peer", status = Status.Created)),
            replyToMessageId = null,
            authorId = "me",
            timestamp = 1,
            text = "text",
        )
    }
}

private inline fun <reified T> stub(noinline invoke: (String, Array<out Any?>) -> Any?): T {
    return T::class.java.cast(
        Proxy.newProxyInstance(
            T::class.java.classLoader,
            arrayOf(T::class.java),
        ) { _, method, args ->
            invoke(method.name, args.orEmpty())
        },
    )
}

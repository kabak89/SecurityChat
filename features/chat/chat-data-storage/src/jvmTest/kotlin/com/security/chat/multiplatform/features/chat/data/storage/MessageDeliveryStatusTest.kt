package com.security.chat.multiplatform.features.chat.data.storage

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.security.chat.multiplatform.common.core.db.SecuredDatabaseDriverFactory
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageRecipientSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.Status
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MessageDeliveryStatusTest {
    @Test
    fun `delivery updates only the matching recipient and notifies message observers`() =
        runTest {
            withStorage { storage ->
                storage.saveMessage(message())
                val changed = backgroundScope.async {
                    storage.observeMessagesChanges("chat").drop(1).first()
                }
                runCurrent()

                assertTrue(storage.receive())
                changed.await()
                val recipients = storage.getNewestMessages(chatId = "chat", limit = 1)
                    .single().recipients.associate { it.userId to it.status }
                assertEquals(Status.ReceivedByReceiver, recipients["peer"])
                assertEquals(Status.Sent, recipients["other"])
                assertEquals(Status.Sent, recipients["me"])
            }
        }

    @Test
    fun `duplicate delivery and sent updates preserve received and read statuses`() =
        runTest {
            withStorage { storage ->
                val statuses = listOf(
                    Status.Created,
                    Status.Sent,
                    Status.ReceivedByReceiver,
                    Status.Read,
                )
                for (initial in statuses) {
                    storage.clearAll()
                    storage.saveMessage(message(status = initial))
                    assertTrue(storage.receive())
                    assertTrue(storage.receive())
                    storage.markMessageSent(id = "message")
                    storage.saveMessage(message(status = Status.Sent))

                    val status = storage.getNewestMessages(chatId = "chat", limit = 1)
                        .single().recipients.single { it.userId == "peer" }.status
                    assertEquals(
                        if (initial == Status.Read) Status.Read else Status.ReceivedByReceiver,
                        status,
                    )
                }
            }
        }

    @Test
    fun `delivery ignores another author chat recipient and missing messages`() =
        runTest {
            withStorage { storage ->
                storage.saveMessage(message())
                assertFalse(storage.receive(authorId = "other"))
                assertFalse(storage.receive(chatId = "another-chat"))
                assertFalse(storage.receive(receivedByUserId = "unknown"))
                assertFalse(storage.receive(receivedByUserId = "me"))
                assertFalse(storage.receive(messageId = "missing"))
                val status = storage.getNewestMessages(chatId = "chat", limit = 1)
                    .single().recipients.single { it.userId == "peer" }.status
                assertEquals(Status.Sent, status)
            }
        }

    @Test
    fun `delivery also updates image message recipients`() =
        runTest {
            withStorage { storage ->
                storage.saveMessage(
                    MessageSM.Image(
                        id = "message",
                        chatId = "chat",
                        recipients = listOf(
                            MessageRecipientSM(
                                userId = "peer",
                                status = Status.Sent,
                            ),
                        ),
                        authorId = "me",
                        timestamp = 1,
                        fileId = "file",
                        key = "key",
                        isDownloaded = true,
                    ),
                )
                assertTrue(storage.receive())
                assertEquals(
                    Status.ReceivedByReceiver,
                    storage.getNewestMessages(chatId = "chat", limit = 1).single()
                        .recipients.single().status,
                )
            }
        }

    @Test
    fun `a reply stops waiting for excluded recipients and preserves early delivery receipts`() {
        runTest {
            withStorage { storage ->
                storage.saveMessage(reply())
                assertTrue(storage.receive())

                storage.markMessageSent(
                    id = "message",
                    acceptedRecipientIds = listOf("me", "peer"),
                )

                val recipients = storage.getNewestMessages(chatId = "chat", limit = 1)
                    .single().recipients.associate { it.userId to it.status }
                assertEquals(
                    mapOf("me" to Status.Sent, "peer" to Status.ReceivedByReceiver),
                    recipients,
                )
            }
        }
    }

    @Test
    fun `a reply accepted for the sender alone does not restore excluded recipients on reconnect`() {
        runTest {
            withStorage { storage ->
                storage.saveMessage(reply())
                storage.markMessageSent(id = "message", acceptedRecipientIds = listOf("me"))

                storage.restoreOutgoingMessageRecipients(
                    chatId = "chat",
                    authorId = "me",
                    recipientUserIds = listOf("other", "peer"),
                )

                val recipients = storage.getNewestMessages(chatId = "chat", limit = 1)
                    .single().recipients
                assertEquals(
                    listOf(MessageRecipientSM(userId = "me", status = Status.Sent)),
                    recipients,
                )
            }
        }
    }

    @Test
    fun `mesh selects unsent text and text with recipients still awaiting delivery`() = runTest {
        withStorage { storage ->
            val pending =
                message().copy(recipients = listOf(MessageRecipientSM("peer", Status.Sent)))
            storage.saveMessage(pending.copy(id = "awaiting-delivery"))
            storage.saveMessage(
                pending.copy(
                    id = "unsent",
                    recipients = listOf(MessageRecipientSM("peer", Status.Created)),
                ),
            )
            storage.saveMessage(
                pending.copy(
                    id = "delivered",
                    recipients = listOf(
                        MessageRecipientSM("me", Status.Sent),
                        MessageRecipientSM("peer", Status.ReceivedByReceiver),
                        MessageRecipientSM("other", Status.Read),
                    ),
                ),
            )
            storage.saveMessage(pending.copy(id = "incoming", authorId = "other"))
            storage.saveMessage(pending.copy(id = "awaiting-deletion"))
            storage.enqueueMessageDeletion(
                chatId = pending.chatId,
                messageId = "awaiting-deletion",
                authorId = "me",
            )
            storage.saveMessage(
                MessageSM.Image(
                    id = "image",
                    chatId = pending.chatId,
                    recipients = pending.recipients,
                    authorId = pending.authorId,
                    timestamp = pending.timestamp,
                    fileId = "file",
                    key = "key",
                    isDownloaded = true,
                ),
            )

            assertEquals(
                listOf("unsent", "awaiting-delivery"),
                storage.getOutgoingTextForMesh("me").map { it.id },
            )
            assertEquals(listOf("unsent"), storage.getUnsentMessages("me").map { it.id })
        }
    }

    @Test
    fun `mesh returns newest messages first and breaks timestamp ties by descending id`() {
        runTest {
            withStorage { storage ->
                val pending = message()
                storage.saveMessage(pending.copy(id = "newer-a", timestamp = 2))
                storage.saveMessage(pending.copy(id = "older", timestamp = 1))
                storage.saveMessage(pending.copy(id = "newer-b", timestamp = 2))

                assertEquals(
                    listOf("newer-b", "newer-a", "older"),
                    storage.getOutgoingTextForMesh("me").map { it.id },
                )
            }
        }
    }

    private suspend fun TestScope.withStorage(block: suspend (ChatStorage) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            ChatDb.Schema.create(driver).await()
            val dispatcher = StandardTestDispatcher(testScheduler)
            val storage = ChatStorageImpl(
                dispatcherProvider = object : DispatcherProviderInterface {
                    override val Default = dispatcher
                    override val IO = dispatcher
                    override val Unconfined = dispatcher
                    override val Main = Dispatchers.Main
                },
                driverFactory = object : SecuredDatabaseDriverFactory {
                    override fun createDriver(
                        databaseName: String,
                        sqlSchema: SqlSchema<QueryResult.AsyncValue<Unit>>,
                        version: Int,
                    ): SqlDriver = driver
                },
            )
            block(storage)
        } finally {
            driver.close()
        }
    }

    private fun message(status: Status = Status.Sent): MessageSM.Text =
        MessageSM.Text(
            sourceMessageId = null,
            sourceAuthorId = null,
            id = "message",
            chatId = "chat",
            recipients = listOf(
                MessageRecipientSM(userId = "me", status = Status.Sent),
                MessageRecipientSM(userId = "peer", status = status),
                MessageRecipientSM(userId = "other", status = Status.Sent),
            ),
            authorId = "me",
            timestamp = 1,
            text = "text",
        )

    private fun reply(): MessageSM.Text {
        val message = message(status = Status.Created)
        return message.copy(replyToMessageId = "original")
    }

    private suspend fun ChatStorage.receive(
        chatId: String = "chat",
        messageId: String = "message",
        authorId: String = "me",
        receivedByUserId: String = "peer",
    ): Boolean =
        markMessageReceived(
            chatId = chatId,
            messageId = messageId,
            authorId = authorId,
            receivedByUserId = receivedByUserId,
        )
}

package com.security.chat.multiplatform.features.chat.domain

import androidx.paging.PagingData
import com.security.chat.multiplatform.common.core.domain.asLceState
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.features.chat.domain.entity.ChatInfo
import com.security.chat.multiplatform.features.chat.domain.entity.FileDescriptor
import com.security.chat.multiplatform.features.chat.domain.entity.ImageMessageDescriptor
import com.security.chat.multiplatform.features.chat.domain.entity.Message
import com.security.chat.multiplatform.features.chat.domain.entity.MessageQuote
import com.security.chat.multiplatform.features.chat.domain.entity.PickedImage
import com.security.chat.multiplatform.features.chat.domain.repo.ChatDraftRepo
import com.security.chat.multiplatform.features.chat.domain.repo.ChatRepo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GroupChatSubscriptionsTest {
    @Test
    fun `messages are marked read only while the chat is active`() =
        runTest {
            val repo = FakeChatRepo()
            val model = startModel(repo)
            runCurrent()

            model.markMessagesReadUpTo.start("hidden").join()
            assertTrue(repo.readMessageIds.isEmpty())

            model.onViewActive()
            model.markMessagesReadUpTo.start("visible").join()
            assertEquals(listOf("visible"), repo.readMessageIds)

            model.onViewInactive()
            model.markMessagesReadUpTo.start("background").join()
            assertEquals(listOf("visible"), repo.readMessageIds)
        }

    @Test
    fun `both subscriptions start after HTTP sync and stop when inactive`() =
        runTest {
            val repo = FakeChatRepo()
            val model = startModel(repo)
            model.onViewActive()
            runCurrent()
            assertEquals(1, repo.syncCount)
            assertFalse(repo.messagesActive)
            assertFalse(repo.eventsActive)

            repo.syncCompleted.complete(Unit)
            runCurrent()
            assertTrue(repo.messagesActive)
            assertTrue(repo.eventsActive)

            model.onViewInactive()
            runCurrent()
            assertFalse(repo.messagesActive)
            assertFalse(repo.eventsActive)
        }

    @Test
    fun `leaving during HTTP sync prevents both subscriptions from starting afterward`() =
        runTest {
            val repo = FakeChatRepo()
            val model = startModel(repo)
            model.onViewActive()
            runCurrent()
            model.onViewInactive()
            runCurrent()
            repo.syncCompleted.complete(Unit)
            runCurrent()
            assertFalse(repo.messagesActive)
            assertFalse(repo.eventsActive)
            assertEquals(0, repo.subscriptionCount)
        }

    @Test
    fun `cancel removes the quote and sending preserves a selected original in the outbox`() {
        runTest {
            val repo = FakeChatRepo()
            val model = startModel(repo)
            val quote = MessageQuote.Text(messageId = "original", text = "Hello")

            model.setCurrentMessageText("First draft")
            model.setReplyQuote(quote)
            model.setReplyQuote(null)
            assertEquals("First draft", model.getCurrentMessageFlow().first())
            model.sendMessage.start().join()

            model.setCurrentMessageText("Second draft")
            model.setReplyQuote(quote)
            model.sendMessage.start().join()

            assertEquals(
                listOf("First draft" to null, "Second draft" to "original"),
                repo.savedTextMessages,
            )
            assertNull(model.getReplyQuoteFlow().first())
            assertEquals("", model.getCurrentMessageFlow().first())
        }
    }

    @Test
    fun `failed enqueue leaves the draft and its reply intact`() {
        runTest {
            val repo = FakeChatRepo()
            val model = startModel(repo)
            val quote = MessageQuote.Text("original", "Hello")
            model.setCurrentMessageText("answer")
            model.setReplyQuote(quote)
            repo.beforeSave = { error("Outbox unavailable") }

            model.sendMessage.start().join()

            assertTrue(repo.savedTextMessages.isEmpty())
            assertEquals("answer", model.getCurrentMessageFlow().first())
            assertEquals(quote, model.getReplyQuoteFlow().first())
        }
    }

    @Test
    fun `editing and selecting another reply while sending preserves both new fields`() {
        runTest {
            val repo = FakeChatRepo()
            val model = startModel(repo)
            val gate = CompletableDeferred<Unit>()
            repo.beforeSave = { gate.await() }
            model.setCurrentMessageText("answer")
            model.setReplyQuote(MessageQuote.Text("original", "Hello"))
            val sending = model.sendMessage.start()
            runCurrent()

            val nextQuote = MessageQuote.Text("next", "Hello again")
            model.setCurrentMessageText("")
            model.setCurrentMessageText("answer")
            model.setReplyQuote(nextQuote)
            gate.complete(Unit)
            sending.join()

            assertEquals("answer" to "original", repo.savedTextMessages.single())
            assertEquals("answer", model.getCurrentMessageFlow().first())
            assertEquals(nextQuote, model.getReplyQuoteFlow().first())
        }
    }

    @Test
    fun `removing a member suspends sending and subscriptions until readmission`() {
        runTest {
            val repo = FakeChatRepo()
            val model = startModel(repo)
            repo.syncCompleted.complete(Unit)
            model.onViewActive()
            runCurrent()
            assertTrue(repo.messagesActive)
            repo.readOnly.value = true
            runCurrent()
            assertFalse(repo.messagesActive)
            assertFalse(repo.eventsActive)
            model.setCurrentMessageText("saved draft")
            model.sendMessage.start().join()
            model.markMessagesReadUpTo.start("unread").join()
            assertTrue(repo.savedTextMessages.isEmpty())
            assertTrue(repo.readMessageIds.isEmpty())
            assertEquals("saved draft", model.getCurrentMessageFlow().first())
            repo.readOnly.value = false
            runCurrent()
            assertTrue(repo.messagesActive)
            assertTrue(repo.eventsActive)
            model.sendMessage.start().join()
            assertEquals("saved draft", repo.savedTextMessages.single().first)
        }
    }

    private fun TestScope.startModel(repo: FakeChatRepo): GroupChatModel {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val model = GroupChatModelImpl(
            chatRepo = repo,
            chatDraftRepo = object : ChatDraftRepo {
                override fun open(chatId: String, owner: CoroutineScope): ChatDraft = ChatDraft()
                override suspend fun clearAll() = Unit
            },
            dispatcherProvider = object : DispatcherProviderInterface {
                override val Default = dispatcher
                override val IO = dispatcher
                override val Unconfined = dispatcher
                override val Main = Dispatchers.Main
            },
        )
        model.start(parentScope = backgroundScope)
        model.syncMessages.jobFlow.asLceState().launchIn(backgroundScope)
        model.sendMessage.jobFlow.asLceState().launchIn(backgroundScope)
        model.setChatId(id = "chat")
        return model
    }

    private class FakeChatRepo : ChatRepo {
        val readOnly = MutableStateFlow(false)
        val syncCompleted = CompletableDeferred<Unit>()
        val readMessageIds = mutableListOf<String>()
        val savedTextMessages = mutableListOf<Pair<String, String?>>()
        var beforeSave: suspend () -> Unit = {}
        var syncCount = 0
        var subscriptionCount = 0
        var messagesActive = false
        var eventsActive = false

        override suspend fun fetchMessages(chatId: String) {
            syncCount++
            syncCompleted.await()
        }

        override suspend fun subscribeToNewMessages(chatId: String) {
            subscriptionCount++
            messagesActive = true
            try {
                awaitCancellation()
            } finally {
                messagesActive = false
            }
        }

        override suspend fun subscribeToEvents(chatId: String) {
            subscriptionCount++
            eventsActive = true
            try {
                awaitCancellation()
            } finally {
                eventsActive = false
            }
        }

        override suspend fun setUserOnline(): Unit = awaitCancellation()

        override suspend fun saveTextMessage(
            message: String,
            chatId: String,
            replyToMessageId: String?,
        ) {
            beforeSave()
            savedTextMessages += message to replyToMessageId
        }

        override suspend fun saveImageMessage(
            chatId: String,
            message: ImageMessageDescriptor,
            replyToMessageId: String?,
        ) = Unit

        override suspend fun markMessagesReadUpTo(chatId: String, messageId: String) {
            assertEquals("chat", chatId)
            readMessageIds += messageId
        }
        override fun getMessagesPager(
            chatId: String,
            initialMessageId: String?,
        ): Flow<PagingData<Message>> = emptyFlow()
        override fun getChatInfoFlow(chatId: String): Flow<ChatInfo?> = emptyFlow()
        override suspend fun copyImageToCache(image: PickedImage): FileDescriptor = error("Unused")
        override suspend fun createEncryptedFile(
            file: FileDescriptor,
            chatId: String,
        ): ImageMessageDescriptor =
            error("Unused")

        override suspend fun deleteMessage(chatId: String, messageId: String) = Unit
        override fun readOnlyFlow(chatId: String): Flow<Boolean> = readOnly
    }
}

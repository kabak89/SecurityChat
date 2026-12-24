package com.security.chat.multiplatform.features.chat.domain

import androidx.paging.PagingData
import com.security.chat.multiplatform.common.core.domain.asLceState
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.features.chat.domain.entity.ChatInfo
import com.security.chat.multiplatform.features.chat.domain.entity.CommentSource
import com.security.chat.multiplatform.features.chat.domain.entity.CommentSummary
import com.security.chat.multiplatform.features.chat.domain.entity.FailedComment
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
import kotlinx.coroutines.flow.flowOf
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
            assertTrue(repo.onlineActive)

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

    @Test
    fun `comment sync subscriptions sending and read receipts use one source`() {
        runTest {
            val repo = FakeChatRepo()
            val model = startComments(repo)
            repo.syncCompleted.complete(Unit)
            model.onViewActive()
            runCurrent()
            model.setCurrentMessageText("Hello!")
            assertFalse(repo.onlineActive)
            assertEquals("root", model.commentSource().first()?.text)
            model.sendMessage.start().join()
            model.markMessagesReadUpTo.start("comment").join()
            assertEquals(listOf<Pair<String, String?>>("Hello!" to null), repo.savedTextMessages)
            assertEquals(List<String?>(5) { "root" }, repo.sourceIds)
            model.onViewInactive()
            runCurrent()
            assertFalse(repo.messagesActive)
            assertFalse(repo.eventsActive)
        }
    }

    private fun TestScope.startModel(repo: FakeChatRepo): GroupChatModel {
        val model = GroupChatModelImpl(
            chatRepo = repo,
            feed = createFeed(repo),
            dispatcherProvider = dispatchers(),
        )
        startFeed(model)
        model.setChatId(id = "chat")
        return model
    }

    private fun TestScope.startComments(repo: FakeChatRepo): CommentsModel {
        val model = CommentsModelImpl(
            chatRepo = repo,
            feed = createFeed(repo),
            dispatcherProvider = dispatchers(),
        )
        startFeed(model)
        model.setSource(chatId = "chat", sourceMessageId = "root")
        return model
    }

    private fun TestScope.startFeed(model: MessageFeedModel) {
        model.start(parentScope = backgroundScope)
        model.syncMessages.jobFlow.asLceState().launchIn(backgroundScope)
        model.sendMessage.jobFlow.asLceState().launchIn(backgroundScope)
    }

    private fun createFeed(repo: FakeChatRepo): MessageFeedImpl {
        val drafts = object : ChatDraftRepo {
            override fun open(
                chatId: String,
                owner: CoroutineScope,
                sourceMessageId: String?,
            ): ChatDraft {
                return ChatDraft().apply {
                    if (sourceMessageId != null) setReply(
                        MessageQuote.Text(
                            messageId = "comment",
                            text = "quote",
                        ),
                    )
                }
            }

            override suspend fun removeThread(chatId: String, sourceMessageId: String) = Unit
            override suspend fun clearAll() = Unit
        }
        return MessageFeedImpl(chatRepo = repo, chatDraftRepo = drafts)
    }

    private fun TestScope.dispatchers(): DispatcherProviderInterface {
        val dispatcher = StandardTestDispatcher(testScheduler)
        return object : DispatcherProviderInterface {
            override val Default = dispatcher
            override val IO = dispatcher
            override val Unconfined = dispatcher
            override val Main = Dispatchers.Main
        }
    }

    private class FakeChatRepo : ChatRepo {
        val readOnly = MutableStateFlow(false)
        val syncCompleted = CompletableDeferred<Unit>()
        val sourceIds = mutableListOf<String?>()
        val readMessageIds = mutableListOf<String>()
        val savedTextMessages = mutableListOf<Pair<String, String?>>()
        var beforeSave: suspend () -> Unit = {}
        var syncCount = 0
        var subscriptionCount = 0
        var messagesActive = false
        var eventsActive = false
        var onlineActive = false

        override fun failedComment(chatId: String): Flow<FailedComment?> = emptyFlow()
        override suspend fun dismissFailedComment(messageId: String) = Unit
        override fun commentSummaries(chatId: String): Flow<Map<String, CommentSummary>> =
            emptyFlow()

        override fun commentSource(chatId: String, messageId: String): Flow<CommentSource?> {
            assertEquals("chat", chatId)
            return flowOf(CommentSource(text = messageId))
        }

        override suspend fun fetchMessages(chatId: String, sourceMessageId: String?) {
            sourceIds += sourceMessageId
            syncCount++
            syncCompleted.await()
        }

        override suspend fun subscribeToNewMessages(chatId: String, sourceMessageId: String?) {
            sourceIds += sourceMessageId
            subscriptionCount++
            messagesActive = true
            try {
                awaitCancellation()
            } finally {
                messagesActive = false
            }
        }

        override suspend fun subscribeToEvents(chatId: String, sourceMessageId: String?) {
            sourceIds += sourceMessageId
            subscriptionCount++
            eventsActive = true
            try {
                awaitCancellation()
            } finally {
                eventsActive = false
            }
        }

        override suspend fun setUserOnline() {
            onlineActive = true
            try {
                awaitCancellation()
            } finally {
                onlineActive = false
            }
        }

        override suspend fun saveTextMessage(
            message: String,
            chatId: String,
            replyToMessageId: String?,
            sourceMessageId: String?,
        ) {
            beforeSave()
            sourceIds += sourceMessageId
            savedTextMessages += message to replyToMessageId
        }

        override suspend fun saveImageMessage(
            chatId: String,
            message: ImageMessageDescriptor,
            replyToMessageId: String?,
        ) = Unit

        override suspend fun markMessagesReadUpTo(
            chatId: String,
            messageId: String,
            sourceMessageId: String?,
        ) {
            assertEquals("chat", chatId)
            sourceIds += sourceMessageId
            readMessageIds += messageId
        }
        override fun getMessagesPager(
            chatId: String,
            initialMessageId: String?,
            sourceMessageId: String?,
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

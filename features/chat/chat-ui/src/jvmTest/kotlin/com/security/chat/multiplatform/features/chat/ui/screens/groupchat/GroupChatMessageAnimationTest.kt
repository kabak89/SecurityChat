package com.security.chat.multiplatform.features.chat.ui.screens.groupchat

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import com.security.chat.multiplatform.common.core.ui.entity.UiLceState
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageStatusUM
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.ChatInfoUM
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class GroupChatMessageAnimationTest {
    private val pages = MutableSharedFlow<PagingData<MessageUM>>(replay = 1)
    private val loaded = LoadStates(
        refresh = LoadState.NotLoading(false),
        prepend = LoadState.NotLoading(true),
        append = LoadState.NotLoading(true),
    )
    private val sent = MessageUM.Outgoing.Text(
        sourceMessageId = null,
        id = "sent",
        text = "Sent message",
        datetimeText = "12:00",
        status = MessageStatusUM.Sent,
        quote = null,
    )
    private val incoming = MessageUM.Incoming.Text(
        sourceMessageId = null,
        id = "incoming",
        text = "Incoming message",
        datetimeText = "12:01",
        senderName = "John",
        quote = null,
    )

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `first message and quick replies fade in independently`() {
        runChatTest {
            present(emptyList())
            present(listOf(sent))
            val sending = contrast(sent)
            assertTrue(sending in 0.01f..0.99f)
            present(listOf(incoming, sent))
            val receiving = contrast(incoming)
            assertTrue(receiving in 0.01f..0.99f)
            assertTrue(contrast(sent) > sending)
            mainClock.advanceTimeBy(160)
            assertTrue(contrast(sent) > 0.99f)
            assertTrue(contrast(incoming) in 0.01f..0.99f)
            mainClock.advanceTimeBy(80)
            assertTrue(contrast(incoming) > 0.99f)
        }
    }

    @Test
    fun `the first synchronized page fades in together`() {
        runChatTest {
            present(listOf(incoming, sent))
            assertTrue(contrast(incoming) in 0.01f..0.99f)
            assertTrue(contrast(sent) in 0.01f..0.99f)
            mainClock.advanceTimeBy(240)
            assertTrue(contrast(incoming) > 0.99f)
            assertTrue(contrast(sent) > 0.99f)
        }
    }

    @Test
    fun `cached history older pages and status changes appear without fading`() {
        assertTrue(pages.tryEmit(PagingData.from(listOf(sent), loaded)))
        runChatTest {
            assertTrue(contrast(sent) > 0.99f)
            present(listOf(sent, incoming))
            assertTrue(contrast(incoming) > 0.99f)
            val recent = sent.copy(id = "recent", text = "New message")
            present(listOf(recent, sent, incoming))
            assertTrue(contrast(recent) in 0.01f..0.99f)
            mainClock.advanceTimeBy(240)
            assertTrue(contrast(recent) > 0.99f)
            present(listOf(recent.copy(status = MessageStatusUM.Read), sent, incoming))
            assertTrue(contrast(recent) > 0.99f)
        }
    }

    @Test
    fun `new messages preserve the reading position in older history`() {
        runChatTest {
            val history = List(40) { sent.copy(id = "id$it", text = "History $it") }
            present(history)
            mainClock.autoAdvance = true
            onNode(hasScrollToIndexAction()).performTouchInput {
                swipeDown(startY = 200f, endY = 650f, durationMillis = 600)
            }
            waitForIdle()
            onNodeWithText(history.first().text).assertDoesNotExist()
            val anchor = history[18].text
            val before = onNodeWithText(anchor)
                .assertIsDisplayed()
                .fetchSemanticsNode().boundsInRoot
            present(listOf(incoming) + history)
            waitForIdle()
            assertEquals(before, onNodeWithText(anchor).fetchSemanticsNode().boundsInRoot)
        }
    }

    private fun runChatTest(block: SkikoComposeUiTest.() -> Unit) {
        runSkikoComposeUiTest(size = Size(width = 412f, height = 900f)) {
            mainClock.autoAdvance = false
            setContent {
                AppTheme(useDarkTheme = false) {
                    GroupChatContent(
                        modifier = Modifier.fillMaxSize(),
                        state = GroupChatState(
                            comments = emptyMap(),
                            message = "",
                            syncState = UiLceState.NotStarted,
                            failedCommentDialog = null,
                            alertDialogDescriptor = null,
                            fullscreenImage = null,
                            chatInfo = ChatInfoUM.empty(),
                            messageMenuId = null,
                            deletingMessageId = null,
                            replyQuote = null,
                        ),
                        messages = pages.collectAsLazyPagingItems(),
                        onBackClicked = {},
                        onMessageEdited = {},
                        onImagePicked = {},
                        onSendMessageClicked = {},
                        onSyncClicked = {},
                        onMoreClicked = {},
                        onCallClicked = {},
                        onImageClicked = {},
                        onFullscreenImageDismissed = {},
                    )
                }
            }
            try {
                mainClock.advanceTimeBy(80)
                block()
            } finally {
                mainClock.autoAdvance = true
            }
        }
    }

    private fun SkikoComposeUiTest.present(messages: List<MessageUM>) {
        assertTrue(pages.tryEmit(PagingData.from(messages, loaded)))
        mainClock.advanceTimeBy(80)
    }

    private fun SkikoComposeUiTest.contrast(message: MessageUM): Float {
        val pixels = onNodeWithText(message.text, useUnmergedTree = true)
            .captureToImage().toPixelMap()
        return (0 until pixels.height).maxOf { y ->
            (0 until pixels.width).maxOf { x -> 1f - pixels[x, y].red }
        }
    }
}

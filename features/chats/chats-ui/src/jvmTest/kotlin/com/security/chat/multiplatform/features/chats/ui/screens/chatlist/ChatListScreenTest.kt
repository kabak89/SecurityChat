package com.security.chat.multiplatform.features.chats.ui.screens.chatlist

import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.test.util.ScreenshotTestBase
import org.junit.jupiter.api.Test

class ChatListScreenTest : ScreenshotTestBase() {

    @Test
    fun chatListContentPreview() {
        runScreenshotTest(screenshotName = "ChatListContentPreview") {
            ChatListContentPreview()
        }
    }

    @Test
    fun `chat list with unread counts and wrapping titles`() {
        runScreenshotTest(screenshotName = "ChatListContentUnreadPreview") {
            ChatListContentUnreadPreview()
        }
    }

    @Test
    fun `chat list with unread counts in dark theme`() {
        runScreenshotTest(screenshotName = "ChatListContentUnreadDarkPreview") {
            ChatListContentUnreadPreview(useDarkTheme = true)
        }
    }

    @Test
    fun chatListContentLoadingPreview() {
        runScreenshotTest(screenshotName = "ChatListContentLoadingPreview") {
            ChatListContentLoadingPreview()
        }
    }

    @Test
    fun `selected chat in the list pane`() {
        runScreenshotTest(
            screenshotName = "SelectedChatListPreview",
            width = 320.dp,
            height = 600.dp,
        ) {
            ChatListContentPreview(selectedChatId = "id-2")
        }
    }

    @Test
    fun `removed group stays in chat list`() {
        runScreenshotTest(screenshotName = "ChatListReadOnlyPreview") {
            ChatListReadOnlyPreview()
        }
    }
}

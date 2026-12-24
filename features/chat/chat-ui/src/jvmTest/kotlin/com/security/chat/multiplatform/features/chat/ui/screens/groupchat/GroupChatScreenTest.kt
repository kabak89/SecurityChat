package com.security.chat.multiplatform.features.chat.ui.screens.groupchat

import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.test.util.ScreenshotTestBase
import org.junit.jupiter.api.Test

class GroupChatScreenTest : ScreenshotTestBase() {

    @Test
    fun groupChatScreenPreview() {
        runScreenshotTest(screenshotName = "GroupChatScreenPreview") {
            GroupChatScreenPreview()
        }
    }

    @Test
    fun `reply panel and quoted messages preview`() {
        runScreenshotTest(screenshotName = "GroupChatReplyPreview") {
            GroupChatReplyPreview()
        }
    }

    @Test
    fun `delete message confirmation preview`() {
        runScreenshotTest(screenshotName = "GroupChatDeleteConfirmationPreview") {
            GroupChatDeleteConfirmationPreview()
        }
    }

    @Test
    fun `first chat in the details pane has no back button`() {
        runScreenshotTest(
            screenshotName = "GroupChatPanePreview",
            width = 520.dp,
            height = 600.dp,
        ) {
            GroupChatPanePreview()
        }
    }

    @Test
    fun `removed member sees saved history without actions`() {
        runScreenshotTest(screenshotName = "GroupChatReadOnlyPreview") {
            GroupChatReadOnlyPreview()
        }
    }

    @Test
    fun `chat with comment links`() {
        runScreenshotTest(screenshotName = "ChatWithCommentsPreview") { ChatWithCommentsPreview() }
    }

    @Test
    fun `unsent comment offers to copy the text`() {
        runScreenshotTest(screenshotName = "FailedCommentPreview") { FailedCommentPreview() }
    }
}

package com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component

import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.test.util.ScreenshotTestBase
import org.junit.jupiter.api.Test

class CommentLinkComponentTest : ScreenshotTestBase() {
    @Test
    fun `read and unread comment links`() {
        runScreenshotTest(screenshotName = "CommentLinkPreview", width = 360.dp, height = 100.dp) {
            CommentLinkPreview()
        }
    }

    @Test
    fun `read and unread comment links in dark theme`() {
        runScreenshotTest(
            screenshotName = "CommentLinkPreviewDark",
            width = 360.dp,
            height = 100.dp,
        ) {
            CommentLinkPreview(useDarkTheme = true)
        }
    }
}

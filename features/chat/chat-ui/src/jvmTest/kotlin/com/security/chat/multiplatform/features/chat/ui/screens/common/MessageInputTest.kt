package com.security.chat.multiplatform.features.chat.ui.screens.common

import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.test.util.ScreenshotTestBase
import org.junit.jupiter.api.Test

class MessageInputTest : ScreenshotTestBase() {
    @Test
    fun `message input with and without attachments`() {
        runScreenshotTest(screenshotName = "MessageInputPreview", width = 360.dp, height = 148.dp) {
            MessageInputPreview()
        }
    }
}

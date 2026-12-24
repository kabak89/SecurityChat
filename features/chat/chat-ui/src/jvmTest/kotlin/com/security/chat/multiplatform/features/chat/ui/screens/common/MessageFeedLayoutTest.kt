package com.security.chat.multiplatform.features.chat.ui.screens.common

import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.test.util.ScreenshotTestBase
import org.junit.jupiter.api.Test

class MessageFeedLayoutTest : ScreenshotTestBase() {
    @Test
    fun `read only feed with toolbar and message`() {
        runScreenshotTest(
            screenshotName = "MessageFeedLayoutPreview",
            width = 360.dp,
            height = 210.dp,
        ) {
            MessageFeedLayoutPreview()
        }
    }
}

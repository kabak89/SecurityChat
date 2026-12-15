package com.security.chat.multiplatform.features.chat.ui.screens.confirmmessage

import com.security.chat.multiplatform.common.core.test.util.ScreenshotTestBase
import org.junit.jupiter.api.Test

class ConfirmMessageScreenTest : ScreenshotTestBase() {
    @Test
    fun `confirmation shows recipient and message`() {
        runScreenshotTest(screenshotName = "ConfirmMessageScreenPreview") {
            ConfirmMessageScreenPreview()
        }
    }

    @Test
    fun `failed confirmation hides private text`() {
        runScreenshotTest(screenshotName = "ConfirmMessageErrorPreview") {
            ConfirmMessageErrorPreview()
        }
    }
}

package com.security.chat.multiplatform.features.chat.ui.screens.comments

import com.security.chat.multiplatform.common.core.test.util.ScreenshotTestBase
import org.junit.jupiter.api.Test

class CommentsScreenTest : ScreenshotTestBase() {
    @Test
    fun `text only comments screen`() {
        runScreenshotTest(screenshotName = "CommentsScreenPreview") { CommentsScreenPreview() }
    }
}

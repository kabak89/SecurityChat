package com.security.chat.multiplatform.features.main.ui.screens.main

import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.test.util.ScreenshotTestBase
import org.junit.jupiter.api.Test

class MainScreenTest : ScreenshotTestBase() {

    @Test
    fun `empty chat pane on a wide screen`() {
        runScreenshotTest(
            screenshotName = "EmptyChatPanePreview",
            width = 520.dp,
            height = 600.dp,
        ) {
            EmptyChatPanePreview()
        }
    }
}

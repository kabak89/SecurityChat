package com.security.chat.multiplatform.common.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.arkivanov.decompose.Child
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.value.MutableValue
import com.arkivanov.essenty.backhandler.BackDispatcher
import com.arkivanov.essenty.backhandler.BackEvent
import com.security.chat.multiplatform.common.core.test.util.ScreenshotTestBase
import org.junit.jupiter.api.Test

class AppChildStackTest : ScreenshotTestBase() {

    @Test
    fun `predictive back shows the previous child behind the active child`() {
        runScreenshotTest(
            screenshotName = "AppChildStackPreview",
            width = 240.dp,
            height = 360.dp,
        ) {
            AppChildStackPreview()
        }
    }
}

@Composable
internal fun AppChildStackPreview() {
    val backDispatcher = remember { BackDispatcher() }
    val stack = remember {
        MutableValue(
            ChildStack(
                active = Child.Created(configuration = "chat", instance = Color.White),
                backStack = listOf(Child.Created(configuration = "chats", instance = Color.Blue)),
            ),
        )
    }

    AppChildStack(
        stack = stack,
        backHandler = backDispatcher,
        onBack = {},
    ) { color ->
        Box(Modifier.fillMaxSize().background(color))
    }

    LaunchedEffect(backDispatcher) {
        val event = BackEvent(swipeEdge = BackEvent.SwipeEdge.LEFT)
        backDispatcher.startPredictiveBack(event)
        backDispatcher.progressPredictiveBack(event.copy(progress = 0.75f))
    }
}

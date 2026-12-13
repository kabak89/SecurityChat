package com.security.chat.multiplatform.common.core.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import com.arkivanov.decompose.Child
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.value.MutableValue
import com.arkivanov.essenty.backhandler.BackDispatcher
import com.arkivanov.essenty.backhandler.BackEvent
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class AppChildStackInteractionTest {

    @Test
    fun `cancelling then completing predictive back pops only once`() {
        runSkikoComposeUiTest {
            val backDispatcher = BackDispatcher()
            val root = ChildStack(configuration = "chats", instance = "Chats")
            val stack = MutableValue(root)
            var backCalls = 0
            setContent {
                AppChildStack(
                    stack = stack,
                    backHandler = backDispatcher,
                    onBack = {
                        backCalls++
                        stack.value = root
                    },
                ) { title ->
                    BasicText(title)
                }
            }

            runOnIdle {
                stack.value = ChildStack(
                    active = Child.Created(configuration = "chat", instance = "Chat"),
                    backStack = listOf(root.active),
                )
            }
            onNodeWithText("Chat").assertIsDisplayed()

            val event = BackEvent(swipeEdge = BackEvent.SwipeEdge.LEFT)
            runOnIdle {
                assertTrue(backDispatcher.startPredictiveBack(event))
                backDispatcher.progressPredictiveBack(event.copy(progress = 0.5f))
                backDispatcher.cancelPredictiveBack()
            }
            onNodeWithText("Chat").assertIsDisplayed()
            runOnIdle {
                assertEquals(0, backCalls)
                assertTrue(backDispatcher.startPredictiveBack(event))
                backDispatcher.progressPredictiveBack(event.copy(progress = 0.75f))
            }
            runOnIdle { assertTrue(backDispatcher.back()) }
            onNodeWithText("Chats").assertIsDisplayed()
            onNodeWithText("Chat").assertDoesNotExist()
            runOnIdle {
                assertEquals(1, backCalls)
                assertFalse(backDispatcher.isEnabled)
            }
        }
    }
}

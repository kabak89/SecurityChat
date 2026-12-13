package com.security.chat.multiplatform

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.network.ConnectivityObserver
import com.security.chat.multiplatform.common.settings.EncryptedSettings
import com.security.chat.multiplatform.fake.MemorySettings
import com.security.chat.multiplatform.fake.inMemoryDatabaseModule
import com.security.chat.multiplatform.fake.mockNetworkModule
import com.security.chat.multiplatform.features.root.component.api.RootComponent
import com.security.chat.multiplatform.testutil.pauseForVideo
import com.security.chat.multiplatform.testutil.runAppUiTest
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.flow.MutableStateFlow
import org.jetbrains.compose.resources.getString
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.koin.dsl.module
import securitychat.common.localization.generated.resources.chat_online_members_template
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
@Tag("ui")
class ChatNavigationUiTest {

    @Test
    fun `a notification opens a second chat over the first one`() {
        val session = module {
            single<EncryptedSettings> {
                MemorySettings().apply {
                    putString("KEY_USER_ID", "Me")
                    putString("KEY_DEVICE_ID", "test-device")
                    putString("KEY_TOKENS", """{"accessToken":"access","refreshToken":"refresh"}""")
                    putBoolean("KEY_IS_ONBOARDING_PASSED", true)
                }
            }
            single<ConnectivityObserver> {
                object : ConnectivityObserver {
                    override val isOnline = MutableStateFlow(false)
                }
            }
        }
        val network = mockNetworkModule { request ->
            val body = when (request.url.encodedPath) {
                "/chats" -> """
                    {"groupChats":[
                        {"id":"first","authorId":"Alice","participantIds":["Me"]},
                        {"id":"second","authorId":"Bob","participantIds":["Me","Alice"]}
                    ]}
                """.trimIndent()

                "/users/info" -> {
                    val id = requireNotNull(request.url.parameters["id"])
                    """{"userId":"$id","login":"$id","publicKey":"test-key"}"""
                }

                "/messages" -> """{"messages":[]}"""
                else -> error("Unexpected request: ${request.url}")
            }
            respond(
                content = body,
                headers = headersOf(
                    HttpHeaders.ContentType,
                    ContentType.Application.Json.toString(),
                ),
            )
        }

        runAppUiTest(
            testModules = listOf(session, network, inMemoryDatabaseModule()),
            videoName = "open-two-chats",
        ) { root ->
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Alice, Me").fetchSemanticsNodes().isNotEmpty()
            }
            pauseForVideo(1.seconds)
            onNodeWithText("Alice, Me").performSemanticsAction(SemanticsActions.OnClick)
            assertChatDisplayed(memberCount = 2)
            pauseForVideo(1.seconds)

            runOnUiThread {
                root.handleDeepLink(RootComponent.DeepLink.OpenGroupChat(chatId = "second"))
            }
            assertChatDisplayed(memberCount = 3)
            pauseForVideo(1.seconds)
        }
    }

    private suspend fun SkikoComposeUiTest.assertChatDisplayed(memberCount: Int) {
        val title = getString(
            resource = StringRes.chat_online_members_template,
            formatArgs = arrayOf(1, memberCount),
        )
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText(title).assertIsDisplayed()
        onNode(hasSetTextAction()).assertIsDisplayed()
    }
}

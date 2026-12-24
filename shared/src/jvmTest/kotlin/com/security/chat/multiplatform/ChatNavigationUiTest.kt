package com.security.chat.multiplatform

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.security.chat.multiplatform.common.core.component.SCOPE_ID_APP
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.network.ConnectivityObserver
import com.security.chat.multiplatform.common.settings.EncryptedSettings
import com.security.chat.multiplatform.fake.MemorySettings
import com.security.chat.multiplatform.fake.inMemoryDatabaseModule
import com.security.chat.multiplatform.fake.mockNetworkModule
import com.security.chat.multiplatform.features.chat.component.api.ChatComponent
import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageRecipientSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.Status
import com.security.chat.multiplatform.features.chats.component.api.ChatsComponent
import com.security.chat.multiplatform.features.chats.data.common.ChatsDataHelper
import com.security.chat.multiplatform.features.main.component.api.MainComponent
import com.security.chat.multiplatform.features.root.component.api.RootComponent
import com.security.chat.multiplatform.testutil.pauseForVideo
import com.security.chat.multiplatform.testutil.runAppUiTest
import io.ktor.client.engine.mock.respond
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import securitychat.common.localization.generated.resources.call_online_participants
import securitychat.common.localization.generated.resources.chat_info_remove
import securitychat.common.localization.generated.resources.chat_info_remove_action
import securitychat.common.localization.generated.resources.chat_info_title
import securitychat.common.localization.generated.resources.chat_online_members_template
import securitychat.common.localization.generated.resources.comments_source_missing
import securitychat.common.localization.generated.resources.common_close
import securitychat.common.localization.generated.resources.create_chat_title
import securitychat.common.localization.generated.resources.group_chat_removed
import securitychat.common.localization.generated.resources.main_select_chat
import securitychat.common.localization.generated.resources.profile_login_label
import securitychat.common.localization.generated.resources.settings_main_profile
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
@Tag("ui")
class ChatNavigationUiTest {

    @Test
    fun `a notification opens a second chat over the first one`() {
        runAppUiTest(
            testModules = chatModules(),
            videoName = "open-two-chats",
        ) { root ->
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Alice, Me").fetchSemanticsNodes().isNotEmpty()
            }
            pauseForVideo(1.seconds)
            onNodeWithText("Alice, Me").performSemanticsAction(SemanticsActions.OnClick)
            assertChatDisplayed(memberCount = 2)
            onNodeWithText("Alice, Me").assertDoesNotExist()
            pauseForVideo(1.seconds)

            runOnUiThread {
                root.handleDeepLink(
                    RootComponent.DeepLink.OpenGroupChat(
                        chatId = "second",
                        sourceMessageId = null,
                    ),
                )
            }
            assertChatDisplayed(memberCount = 3)
            pauseForVideo(1.seconds)
        }
    }

    @OptIn(ExperimentalDecomposeApi::class)
    @Test
    fun `wide window keeps the chat list beside conversations and hides it for other screens`() {
        val width = mutableStateOf(840.dp)
        runAppUiTest(
            testModules = chatModules(),
            videoName = "split-view",
            size = Size(width = 840f, height = 600f),
            windowModifier = { Modifier.width(width.value) },
        ) { root ->
            val placeholder = getString(StringRes.main_select_chat)
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Alice, Me").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText(placeholder).assertIsDisplayed()
            onNodeWithText("Alice, Me").assertWidthIsEqualTo(320.dp)
            pauseForVideo(600.milliseconds)
            onNodeWithText("Alice, Me").performSemanticsAction(SemanticsActions.OnClick)
            assertChatDisplayed(memberCount = 2)
            onNodeWithText("Alice, Me").assertIsSelected()
            onNodeWithText(placeholder).assertDoesNotExist()
            pauseForVideo(600.milliseconds)

            val main = assertIs<RootComponent.Child.Main>(root.childStack.value.active.instance)
                .component
            val details = checkNotNull(main.panels.value.details).instance
            val first = assertIs<MainComponent.Child.Chat>(details.childStack.value.active.instance)
            val group = assertIs<ChatComponent.Child.GroupChat>(
                first.component.childStack.value.active.instance,
            ).component
            runOnUiThread { group.onMoreClicked() }
            onNodeWithText(getString(StringRes.chat_info_title)).assertIsDisplayed()
            onNodeWithText("Alice, Me").assertIsSelected()
            pauseForVideo(600.milliseconds)
            runOnUiThread { main.onBackClicked() }
            assertChatDisplayed(memberCount = 2)
            runOnUiThread { group.onCallClicked() }
            onNodeWithText(getString(StringRes.call_online_participants)).assertIsDisplayed()
            onNodeWithText("Alice, Me").assertIsSelected()
            pauseForVideo(600.milliseconds)

            onNodeWithText("Bob, Alice, Me").performSemanticsAction(SemanticsActions.OnClick)
            assertChatDisplayed(memberCount = 3)
            onNodeWithText(getString(StringRes.call_online_participants)).assertDoesNotExist()
            onNodeWithText("Bob, Alice, Me").assertIsSelected()
            onNode(hasSetTextAction()).performTextInput("Draft")
            pauseForVideo(600.milliseconds)

            runOnUiThread { width.value = 839.dp }
            onNodeWithText("Alice, Me").assertDoesNotExist()
            onNodeWithText("Draft").assertIsDisplayed()
            pauseForVideo(600.milliseconds)
            runOnUiThread { width.value = 840.dp }
            onNodeWithText("Bob, Alice, Me").assertIsSelected()
            onNodeWithText("Draft").assertIsDisplayed()

            val chats = main.panels.value.main.instance
            val list = assertIs<ChatsComponent.Child.ChatList>(
                chats.childStack.value.active.instance,
            ).component
            runOnUiThread { list.onSettingsClicked() }
            onNodeWithText(getString(StringRes.settings_main_profile)).assertIsDisplayed()
            onNodeWithText("Bob, Alice, Me").assertDoesNotExist()
            pauseForVideo(600.milliseconds)
            runOnUiThread {
                root.handleDeepLink(
                    RootComponent.DeepLink.OpenGroupChat(
                        chatId = "first",
                        sourceMessageId = null,
                    ),
                )
            }
            assertChatDisplayed(memberCount = 2)
            onNodeWithText("Alice, Me").assertIsSelected()
            pauseForVideo(600.milliseconds)
            runOnUiThread { main.onBackClicked() }
            onNodeWithText(getString(StringRes.settings_main_profile)).assertIsDisplayed()
            onNodeWithText("Alice, Me").assertDoesNotExist()
            onNodeWithText(getString(StringRes.settings_main_profile))
                .performSemanticsAction(SemanticsActions.OnClick)
            onNodeWithText(getString(StringRes.profile_login_label)).assertIsDisplayed()
            onNodeWithText("Bob, Alice, Me").assertDoesNotExist()
            pauseForVideo(600.milliseconds)
            val settings = assertIs<MainComponent.Child.Settings>(
                details.childStack.value.active.instance,
            ).component
            runOnUiThread { settings.onBackClicked() }
            onNodeWithText(getString(StringRes.settings_main_profile)).assertIsDisplayed()
            runOnUiThread { main.onBackClicked() }
            onNodeWithText("Bob, Alice, Me").assertIsSelected()
            onNodeWithText("Draft").assertIsDisplayed()

            runOnUiThread { list.onAddClicked() }
            onNodeWithText(getString(StringRes.create_chat_title)).assertIsDisplayed()
            onNodeWithText("Bob, Alice, Me").assertDoesNotExist()
            pauseForVideo(600.milliseconds)
            runOnUiThread { main.onBackClicked() }
            onNodeWithText("Bob, Alice, Me").assertIsSelected()
            onNodeWithText("Draft").assertIsDisplayed()
            pauseForVideo(600.milliseconds)
        }
    }

    @Test
    fun `switching chats in split view keeps the message field in place`() {
        runAppUiTest(
            testModules = chatModules(),
            videoName = "split-view-chat-drafts",
            size = Size(width = 840f, height = 600f),
        ) {
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Alice, Me").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Alice, Me").performSemanticsAction(SemanticsActions.OnClick)
            assertChatDisplayed(memberCount = 2)
            val left = onNode(hasSetTextAction()).fetchSemanticsNode().positionInRoot.x
            onNode(hasSetTextAction()).performTextInput("First draft")
            pauseForVideo(1.seconds)

            mainClock.autoAdvance = false
            try {
                onNodeWithText("Bob, Alice, Me").performSemanticsAction(SemanticsActions.OnClick)
                mainClock.advanceTimeBy(64)
                onNodeWithText("Bob, Alice, Me").assertIsSelected()
                assertEquals(left, onNode(hasSetTextAction()).fetchSemanticsNode().positionInRoot.x)
            } finally {
                mainClock.autoAdvance = true
            }
            assertChatDisplayed(memberCount = 3)
            onNodeWithText("First draft").assertDoesNotExist()
            onNode(hasSetTextAction()).performTextInput("Second draft")
            pauseForVideo(1.seconds)
            onNodeWithText("Alice, Me").performSemanticsAction(SemanticsActions.OnClick)
            assertChatDisplayed(memberCount = 2)
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("First draft").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("First draft").assertIsDisplayed()
            onNodeWithText("Second draft").assertDoesNotExist()
            pauseForVideo(1.seconds)
        }
    }

    @OptIn(ExperimentalDecomposeApi::class)
    @Test
    fun `chat creator removes a participant after confirmation`() {
        runAppUiTest(
            testModules = chatModules(asAuthor = true),
            videoName = "remove-chat-participant",
            size = Size(width = 840f, height = 600f),
        ) { root ->
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Me, Alice").fetchSemanticsNodes().isNotEmpty()
            }
            pauseForVideo(600.milliseconds)
            onNodeWithText("Me, Alice").performSemanticsAction(SemanticsActions.OnClick)
            assertChatDisplayed(memberCount = 2)
            pauseForVideo(1.seconds)
            val main =
                assertIs<RootComponent.Child.Main>(root.childStack.value.active.instance).component
            val details = checkNotNull(main.panels.value.details).instance
            val chat = assertIs<MainComponent.Child.Chat>(details.childStack.value.active.instance)
            val group =
                assertIs<ChatComponent.Child.GroupChat>(chat.component.childStack.value.active.instance)
            runOnUiThread { group.component.onMoreClicked() }
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Alice").fetchSemanticsNodes().isNotEmpty()
            }
            val action = getString(StringRes.chat_info_remove_action, "Alice")
            pauseForVideo(1.seconds)
            onNodeWithContentDescription(action).performClick()
            val confirm = getString(StringRes.chat_info_remove)
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(confirm).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Me, Alice").assertIsDisplayed()
            pauseForVideo(1500.milliseconds)
            onNodeWithText(confirm).performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Me, Alice").fetchSemanticsNodes().isEmpty()
            }
            onNodeWithText("Alice").assertDoesNotExist()
            onNodeWithContentDescription(action).assertDoesNotExist()
            pauseForVideo(1.seconds)
            runOnUiThread { main.onBackClicked() }
            assertChatDisplayed(memberCount = 1)
            pauseForVideo(1.seconds)
        }
    }

    @Test
    fun `exclusion keeps the open chat read only until the member returns`() {
        val removed = MutableStateFlow(false)
        runAppUiTest(
            testModules = chatModules(removed = removed),
            videoName = "chat-read-only-until-readded",
            size = Size(width = 840f, height = 600f),
        ) { root ->
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Alice, Me").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Alice, Me").performSemanticsAction(SemanticsActions.OnClick)
            assertChatDisplayed(memberCount = 2)
            pauseForVideo(1.seconds)
            val helper = root.getDiScope().get<ChatsDataHelper>()
            val appScope = root.getDiScope().get<CoroutineScope>(named(SCOPE_ID_APP))
            removed.value = true
            appScope.launch { helper.refreshChats() }
            val notice = getString(StringRes.group_chat_removed)
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(notice).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Alice, Me").assertIsDisplayed()
            onNode(hasSetTextAction()).assertDoesNotExist()
            pauseForVideo(1500.milliseconds)
            removed.value = false
            appScope.launch { helper.refreshChats() }
            assertChatDisplayed(memberCount = 2)
            onNodeWithText(notice).assertDoesNotExist()
            pauseForVideo(1.seconds)
        }
    }

    @OptIn(ExperimentalDecomposeApi::class)
    @Test
    fun `text comments keep the parent draft and clear only the thread indicator`() {
        runAppUiTest(testModules = chatModules(), videoName = "message-comments") { root ->
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Alice, Me").fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithText("Alice, Me").performSemanticsAction(SemanticsActions.OnClick)
            assertChatDisplayed(memberCount = 2)
            val main =
                assertIs<RootComponent.Child.Main>(root.childStack.value.active.instance).component
            val details = checkNotNull(main.panels.value.details).instance
            val chat =
                assertIs<MainComponent.Child.Chat>(details.childStack.value.active.instance).component
            val storage = chat.getDiScope().get<ChatStorage>()
            val appScope = chat.getDiScope().get<CoroutineScope>(named(SCOPE_ID_APP))
            val original = MessageSM.Text(
                id = "source",
                chatId = "first",
                recipients = listOf(MessageRecipientSM("Me", Status.ReceivedByReceiver)),
                authorId = "Alice",
                timestamp = 1,
                text = "Weekend plans\nShall we go hiking?",
                sourceMessageId = null,
                sourceAuthorId = null,
                replyToMessageId = null,
            )
            appScope.launch { storage.saveMessage(original) }
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithTag("message_actions_source").fetchSemanticsNodes().isNotEmpty()
            }
            onNode(hasSetTextAction()).performTextInput("Main chat draft")
            onNodeWithTag("message_comments").assertDoesNotExist()
            onNodeWithTag("message_actions_source").performClick()
            pauseForVideo(600.milliseconds)
            onNodeWithTag("message_comment_action").performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Weekend plans").fetchSemanticsNodes().isNotEmpty()
            }
            pauseForVideo(600.milliseconds)
            onNodeWithText("Main chat draft").assertDoesNotExist()
            onNode(hasSetTextAction()).performTextInput("Saturday works for me")
            onNodeWithTag("send_text").performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("Saturday works for me").fetchSemanticsNodes().isNotEmpty()
            }
            pauseForVideo(700.milliseconds)
            runOnUiThread { chat.onBackClicked() }
            assertChatDisplayed(memberCount = 2)
            pauseForVideo(600.milliseconds)
            onNodeWithText("Main chat draft").assertIsDisplayed()
            onNodeWithText("Saturday works for me").assertDoesNotExist()
            onNodeWithTag("message_comments").assertIsDisplayed()
            onNodeWithTag("message_comments_unread", useUnmergedTree = true).assertDoesNotExist()
            appScope.launch {
                storage.saveMessage(
                    original.copy(
                        id = "comment",
                        sourceMessageId = "source",
                        sourceAuthorId = "Alice",
                        text = "See you Saturday!",
                        timestamp = 2,
                    ),
                )
            }
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithTag(
                    "message_comments_unread",
                    useUnmergedTree = true,
                ).fetchSemanticsNodes().isNotEmpty()
            }
            pauseForVideo(700.milliseconds)
            onNodeWithTag("message_comments").performClick()
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("See you Saturday!").fetchSemanticsNodes().isNotEmpty()
            }
            pauseForVideo(700.milliseconds)
            onNodeWithTag("message_actions_comment").assertDoesNotExist()
            runOnUiThread { chat.onBackClicked() }
            assertChatDisplayed(memberCount = 2)
            pauseForVideo(700.milliseconds)
            onNodeWithTag("message_comments").assertIsDisplayed()
            onNodeWithTag("message_comments_unread", useUnmergedTree = true).assertDoesNotExist()
            onNodeWithText("Main chat draft").assertIsDisplayed()

            runOnUiThread { main.openGroupChat(chatId = "first", sourceMessageId = "source") }
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText("See you Saturday!").fetchSemanticsNodes().isNotEmpty()
            }
            pauseForVideo(500.milliseconds)
            appScope.launch {
                storage.deleteMessage(
                    chatId = original.chatId,
                    messageId = original.id,
                    deletedByUserId = original.authorId,
                )
            }
            val unavailable = getString(StringRes.comments_source_missing)
            waitUntil(timeoutMillis = 5_000) {
                onAllNodesWithText(unavailable).fetchSemanticsNodes().isNotEmpty()
            }
            onNodeWithTag("send_text").assertDoesNotExist()
            pauseForVideo(700.milliseconds)
            onNodeWithText(getString(StringRes.common_close)).performClick()
            assertChatDisplayed(memberCount = 2)
            pauseForVideo(500.milliseconds)
            onNodeWithTag("message_comments").assertDoesNotExist()
            onNodeWithText("Main chat draft").assertIsDisplayed()
        }
    }

    private fun chatModules(
        asAuthor: Boolean = false,
        removed: MutableStateFlow<Boolean> = MutableStateFlow(false),
    ): List<Module> {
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
        val firstChat = if (asAuthor) {
            """{"id":"first","authorId":"Me","participantIds":["Alice"]}"""
        } else {
            """{"id":"first","authorId":"Alice","participantIds":["Me"]}"""
        }
        val network = mockNetworkModule { request ->
            val body = when (request.url.encodedPath) {
                "/chats" -> if (removed.value) {
                    """{"groupChats":[],"removedGroupChatIds":["first"]}"""
                } else {
                    """
                        {"groupChats":[
                            $firstChat,
                            {"id":"second","authorId":"Bob","participantIds":["Me","Alice"]}
                        ]}
                    """.trimIndent()
                }

                "/chats/participants/remove" -> {
                    check(asAuthor)
                    """{"chatId":"first","authorId":"Me","participantIds":[]}"""
                }

                "/users/info" -> {
                    val id = requireNotNull(request.url.parameters["id"])
                    """{"userId":"$id","login":"$id","publicKey":"test-key"}"""
                }

                "/chats/info" -> firstChat
                "/profile" -> """{"id":"Me","login":"Me"}"""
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

        return listOf(session, network, inMemoryDatabaseModule())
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

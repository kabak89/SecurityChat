package com.security.chat.multiplatform

import com.security.chat.multiplatform.common.core.component.SCOPE_ID_APP
import com.security.chat.multiplatform.common.core.files.FileManager
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.settings.EncryptedSettings
import com.security.chat.multiplatform.common.settings.PublicSettings
import com.security.chat.multiplatform.di.commonAppDiModules
import com.security.chat.multiplatform.fake.MemorySettings
import com.security.chat.multiplatform.fake.inMemoryDatabaseModule
import com.security.chat.multiplatform.features.chat.data.storage.ChatDraftStorage
import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chat.data.storage.entity.ChatDraftSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chat.domain.entity.MessageQuote
import com.security.chat.multiplatform.features.chat.domain.repo.ChatDraftRepo
import com.security.chat.multiplatform.features.settings.data.common.SettingsDataHelper
import com.security.chat.multiplatform.features.user.data.storage.UserStorage
import dev.mokkery.answering.returns
import dev.mokkery.everySuspend
import dev.mokkery.mock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.koin.core.Koin
import org.koin.core.qualifier.named
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame

class ChatDraftTest {
    private val settings = MemorySettings().apply { putString("KEY_USER_ID", "me") }

    @Test
    fun `thread drafts survive reopening and deleting a source clears only that thread`() {
        runTest {
            withDrafts { koin ->
                val repo = koin.get<ChatDraftRepo>()
                for (id in listOf(null, "a", "b")) {
                    val draft =
                        repo.open(chatId = "A", owner = backgroundScope, sourceMessageId = id)
                    draft.setText(id ?: "main")
                    draft.flush()
                }
                runCurrent()
                repo.removeThread("A", "a")
            }
            withDrafts { koin ->
                val repo = koin.get<ChatDraftRepo>()
                val main = repo.open("A", backgroundScope)
                val a = repo.open(chatId = "A", owner = backgroundScope, sourceMessageId = "a")
                val b = repo.open(chatId = "A", owner = backgroundScope, sourceMessageId = "b")
                runCurrent()
                assertEquals("main", main.state.value.text)
                assertEquals("", a.state.value.text)
                assertEquals("b", b.state.value.text)
            }
        }
    }

    @Test
    fun `edits are debounced per chat and survive recreating the application`() {
        runTest {
            withDrafts { koin ->
                val repo = koin.get<ChatDraftRepo>()
                val storage = koin.get<ChatDraftStorage>()
                val first = repo.open("A", backgroundScope)
                val second = repo.open("B", backgroundScope)
                first.setText("partial")
                advanceTimeBy(150)
                first.setText("  Привет 👋\n  ")
                second.setText("other")
                second.flush()
                runCurrent()
                assertEquals("other", storage.getDraft("me", "B")?.text)
                advanceTimeBy(299)
                assertNull(storage.getDraft("me", "A"))
                advanceTimeBy(1)
                runCurrent()
                assertEquals("  Привет 👋\n  ", storage.getDraft("me", "A")?.text)
            }
            withDrafts { koin ->
                val repo = koin.get<ChatDraftRepo>()
                val first = repo.open("A", backgroundScope)
                val second = repo.open("B", backgroundScope)
                runCurrent()
                assertEquals("  Привет 👋\n  ", first.state.value.text)
                assertEquals("other", second.state.value.text)
                first.setText("")
                runCurrent()
                assertNull(koin.get<ChatDraftStorage>().getDraft("me", "A"))
                assertEquals("other", koin.get<ChatDraftStorage>().getDraft("me", "B")?.text)
            }
        }
    }

    @Test
    fun `immediate reopen shares pending edits and the last close flushes before debounce`() {
        runTest {
            withDrafts { koin ->
                val repo = koin.get<ChatDraftRepo>()
                val owner = CoroutineScope(Job())
                val first = repo.open("A", owner)
                first.setText("first")
                owner.cancel()
                val nextOwner = CoroutineScope(Job())
                val reopened = repo.open("A", nextOwner)
                assertSame(first, reopened)
                reopened.setText("last")
                nextOwner.cancel()
                runCurrent()
                assertEquals("last", koin.get<ChatDraftStorage>().getDraft("me", "A")?.text)
                val restored = repo.open("A", backgroundScope)
                assertNotSame(first, restored)
                runCurrent()
                assertEquals("last", restored.state.value.text)
            }
        }
    }

    @Test
    fun `restoring only looks up the original in the same chat and drops missing replies`() {
        runTest {
            withDrafts { koin ->
                koin.get<ChatStorage>().saveMessage(
                    MessageSM.Text(
                        sourceMessageId = null,
                        sourceAuthorId = null,
                        id = "original",
                        chatId = "A",
                        recipients = emptyList(),
                        authorId = "you",
                        timestamp = 1L,
                        text = "quote",
                    ),
                )
                val storage = koin.get<ChatDraftStorage>()
                val stored = ChatDraftSM("answer", "original")
                storage.saveDraft(userId = "me", chatId = "A", draft = stored)
                storage.saveDraft(userId = "me", chatId = "B", draft = stored)
                val repo = koin.get<ChatDraftRepo>()
                val first = repo.open("A", backgroundScope)
                val second = repo.open("B", backgroundScope)
                first.appendSharedText("shared")
                assertEquals("", first.state.value.text)
                runCurrent()
                assertEquals("answer\nshared", first.state.value.text)
                assertEquals(MessageQuote.Text("original", "quote"), first.state.value.replyQuote)
                assertEquals("answer", second.state.value.text)
                assertNull(second.state.value.replyQuote)
                first.sent(first.state.value, clearText = true)
                second.flush()
                runCurrent()
                assertNull(storage.getDraft("me", "A"))
                assertEquals(ChatDraftSM("answer", null), storage.getDraft("me", "B"))
            }
        }
    }

    @Test
    fun `late restore cannot replace typing or resurrect a sent reply`() {
        runTest {
            withDrafts { koin ->
                val repo = koin.get<ChatDraftRepo>()
                val storage = koin.get<ChatDraftStorage>()
                storage.saveDraft(userId = "me", chatId = "A", draft = ChatDraftSM("old", null))
                val draft = repo.open("A", backgroundScope)
                draft.setText("new")
                draft.setReply(MessageQuote.Text("reply", "quoted"))
                draft.flush()
                runCurrent()
                assertEquals(ChatDraftSM("new", "reply"), storage.getDraft("me", "A"))
                draft.sent(draft.state.value, clearText = false)
                runCurrent()
                assertEquals(ChatDraftSM("new", null), storage.getDraft("me", "A"))
            }
        }
    }

    @Test
    fun `accounts are isolated and logout removes pending and saved drafts`() {
        runTest {
            withDrafts { koin ->
                val repo = koin.get<ChatDraftRepo>()
                val storage = koin.get<ChatDraftStorage>()
                val first = repo.open("A", backgroundScope)
                first.setText("private")
                first.flush()
                runCurrent()
                assertEquals("private", storage.getDraft("me", "A")?.text)
                koin.get<UserStorage>().saveUserId("other")
                val second = repo.open("A", backgroundScope)
                runCurrent()
                assertEquals("", second.state.value.text)
                second.setText("pending")
                runCurrent()
                koin.get<SettingsDataHelper>().clearLocalStorages()
                assertEquals("", first.state.value.text)
                assertEquals("", second.state.value.text)
                second.setText("stale")
                first.flush()
                second.flush()
                advanceTimeBy(500)
                assertNull(storage.getDraft("me", "A"))
                assertNull(storage.getDraft("other", "A"))
            }
        }
    }

    @Test
    fun `large unicode drafts and the index can span multiple encrypted values`() {
        runTest {
            withDrafts { koin ->
                val storage = koin.get<ChatDraftStorage>()
                val large = ChatDraftSM("🙂Привет\n".repeat(1_000), null)
                val small = ChatDraftSM("short", null)
                repeat(100) { index ->
                    storage.saveDraft(userId = "me", chatId = "$index", draft = small)
                }
                storage.saveDraft(userId = "me", chatId = "0", draft = large)
                assertEquals(large, storage.getDraft("me", "0"))
                storage.saveDraft(userId = "me", chatId = "0", draft = small)
                assertEquals(small, storage.getDraft("me", "0"))
                storage.clearAll()
                repeat(100) { index -> assertNull(storage.getDraft("me", "$index")) }
                assertEquals("me", settings.getString("KEY_USER_ID"))
            }
        }
    }

    private suspend fun TestScope.withDrafts(block: suspend (Koin) -> Unit) {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val appScope = CoroutineScope(dispatcher)
        val overrides = module {
            single<CoroutineScope>(named(SCOPE_ID_APP)) { appScope }
            single<EncryptedSettings> { settings }
            single<PublicSettings> { MemorySettings() }
            single<FileManager> {
                mock {
                    everySuspend { getImagesDirectoryPath() } returns "images"
                    everySuspend { clearAllFiles() } returns Unit
                }
            }
            single<DispatcherProviderInterface> {
                object : DispatcherProviderInterface {
                    override val Default = dispatcher
                    override val IO = dispatcher
                    override val Unconfined = dispatcher
                    override val Main = Dispatchers.Main
                }
            }
        }
        val app = koinApplication {
            modules(commonAppDiModules + inMemoryDatabaseModule() + overrides)
        }
        try {
            block(app.koin)
        } finally {
            appScope.cancel()
            app.close()
        }
    }
}

package com.security.chat.multiplatform.features.chat.ui.screens.comments

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import com.security.chat.multiplatform.common.analytics.Analytics
import com.security.chat.multiplatform.common.core.domain.BaseModel
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.entity.PrintableText
import com.security.chat.multiplatform.common.core.ui.entity.rawPrintableText
import com.security.chat.multiplatform.features.chat.domain.CommentsModel
import com.security.chat.multiplatform.features.chat.domain.entity.CommentSource
import com.security.chat.multiplatform.features.chat.domain.entity.Message
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.Test
import ru.kode.remo.Task0
import ru.kode.remo.Task1
import securitychat.common.localization.generated.resources.comments_photo
import securitychat.common.localization.generated.resources.comments_title
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CommentsViewModelTest {
    @Test
    fun `a missing original is reported only after sync or after it disappears`() {
        withComments { model, vm ->
            assertEquals(SourceStatus.Loading, vm.viewState.value.source)
            vm.onMessageEdited("Too early")
            vm.onSendMessageClicked()
            assertEquals("", model.draft.value)
            assertTrue(model.sent.isEmpty())

            model.syncMessages.start().join()
            runCurrent()
            assertEquals(SourceStatus.Unavailable, vm.viewState.value.source)
            assertFalse(vm.viewState.value.canSend)
        }
    }

    @Test
    fun `comments follow the original and membership without losing the draft`() {
        withComments { model, vm ->
            model.source.value = CommentSource(text = "Original")
            runCurrent()
            assertEquals(rawPrintableText("Original"), vm.viewState.value.title)
            vm.onMessageEdited("A comment")
            runCurrent()
            assertEquals("A comment", vm.viewState.value.message)

            model.readOnly.value = true
            runCurrent()
            vm.onMessageEdited("Ignored")
            vm.onSendMessageClicked()
            runCurrent()
            assertTrue(model.sent.isEmpty())
            assertEquals("A comment", vm.viewState.value.message)

            model.readOnly.value = false
            runCurrent()
            vm.onSendMessageClicked()
            runCurrent()
            assertEquals(listOf("A comment"), model.sent)

            model.source.value = null
            runCurrent()
            assertEquals(SourceStatus.Unavailable, vm.viewState.value.source)
            assertFalse(vm.viewState.value.canSend)
            assertEquals(
                StringRes.comments_title,
                assertIs<PrintableText.StringRes>(vm.viewState.value.title).resId,
            )
        }
    }

    @Test
    fun `photo and blank first line have localized titles`() {
        withComments { model, vm ->
            model.source.value = CommentSource(text = null)
            runCurrent()
            assertEquals(
                StringRes.comments_photo,
                assertIs<PrintableText.StringRes>(vm.viewState.value.title).resId,
            )
            model.source.value = CommentSource(text = "   ")
            runCurrent()
            assertEquals(
                StringRes.comments_title,
                assertIs<PrintableText.StringRes>(vm.viewState.value.title).resId,
            )
        }
    }

    private fun withComments(block: suspend TestScope.(FakeCommentsModel, CommentsViewModel) -> Unit) {
        runTest {
            val dispatcher = StandardTestDispatcher(testScheduler)
            Dispatchers.setMain(dispatcher)
            val model = FakeCommentsModel(dispatcher)
            model.start(parentScope = backgroundScope)
            val vm = CommentsViewModel(
                commentsModel = model,
                analytics = object : Analytics {
                    override fun logEvent(name: String, params: Map<String, String>) = Unit
                    override fun logScreenView(screenName: String, screenClass: String?) = Unit
                },
            )
            try {
                vm.viewState.launchIn(backgroundScope)
                runCurrent()
                block(model, vm)
            } finally {
                vm.viewModelScope.cancel()
                Dispatchers.resetMain()
            }
        }
    }

    private class FakeCommentsModel(dispatcher: CoroutineDispatcher) : BaseModel(dispatcher),
        CommentsModel {
        val source = MutableStateFlow<CommentSource?>(null)
        val readOnly = MutableStateFlow(false)
        val draft = MutableStateFlow("")
        val sent = mutableListOf<String>()

        override val sendMessage: Task0<Unit> = task { -> sent += draft.value }
        override val syncMessages: Task0<Unit> = task { -> }
        override val markMessagesReadUpTo: Task1<String, Unit> = task { _ -> }

        override fun setSource(chatId: String, sourceMessageId: String) = Unit
        override fun commentSource(): Flow<CommentSource?> = source
        override fun readOnlyFlow(): Flow<Boolean> = readOnly
        override fun getCurrentMessageFlow(): Flow<String> = draft
        override fun getMessagesPager(initialMessageId: String?): Flow<PagingData<Message>> =
            emptyFlow()

        override fun onViewActive() = Unit
        override fun onViewInactive() = Unit
        override fun flushDraft() = Unit

        override fun setCurrentMessageText(text: String) {
            draft.value = text
        }
    }
}

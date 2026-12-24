package com.security.chat.multiplatform.features.chat.ui.screens.common

import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.map
import com.security.chat.multiplatform.common.analytics.Analytics
import com.security.chat.multiplatform.common.core.domain.asLceState
import com.security.chat.multiplatform.common.core.ui.entity.UiLceState
import com.security.chat.multiplatform.common.core.ui.mappers.toUiLceState
import com.security.chat.multiplatform.features.chat.domain.MessageFeedModel
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageUM
import com.security.chat.multiplatform.features.chat.ui.screens.common.mapper.toUi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

internal class MessageFeedPresenter(
    private val model: MessageFeedModel,
    private val scope: CoroutineScope,
    private val analytics: Analytics,
    initialMessageIds: Flow<String?> = flowOf(null),
) {
    private val newestVisibleMessageId = MutableStateFlow<String?>(null)

    val messages: Flow<PagingData<MessageUM>> = initialMessageIds
        .flatMapLatest { model.getMessagesPager(initialMessageId = it) }
        .map { page ->
            page.map { it.toUi() }.filter { it !is MessageUM.Nothing }
        }
        .cachedIn(scope)

    val draftText: Flow<String> = model.getCurrentMessageFlow()
    val syncState: Flow<UiLceState> =
        model.syncMessages.jobFlow.asLceState().map { it.toUiLceState() }

    fun observeVisibleMessages(activeFlow: Flow<Boolean>) {
        activeFlow
            .flatMapLatest { active ->
                if (active) newestVisibleMessageId else emptyFlow()
            }
            .filterNotNull()
            .onEach { messageId -> model.markMessagesReadUpTo.start(messageId).join() }
            .launchIn(scope)
    }

    fun onNewestVisibleMessageChanged(messageId: String?) {
        newestVisibleMessageId.value = messageId
    }

    fun onMessageEdited(text: String) {
        model.setCurrentMessageText(text)
    }

    fun sendMessage() {
        analytics.logEvent("chat_message_sent")
        model.sendMessage.start()
    }
}

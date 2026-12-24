package com.security.chat.multiplatform.features.chat.domain

import androidx.paging.PagingData
import com.security.chat.multiplatform.common.core.domain.ScopedModel
import com.security.chat.multiplatform.common.core.domain.startOnSubscribe
import com.security.chat.multiplatform.features.chat.domain.entity.Message
import com.security.chat.multiplatform.features.chat.domain.repo.ChatDraftRepo
import com.security.chat.multiplatform.features.chat.domain.repo.ChatRepo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import ru.kode.remo.Task0
import ru.kode.remo.Task1

public interface MessageFeed {
    public fun setCurrentMessageText(text: String)
    public fun getCurrentMessageFlow(): Flow<String>
    public fun getMessagesPager(initialMessageId: String? = null): Flow<PagingData<Message>>
    public fun onViewActive()
    public fun onViewInactive()
    public fun flushDraft()
}

public interface MessageFeedModel : ScopedModel, MessageFeed {
    public val sendMessage: Task0<Unit>
    public val syncMessages: Task0<Unit>
    public val markMessagesReadUpTo: Task1<String, Unit>
}

internal class MessageFeedImpl(
    private val chatRepo: ChatRepo,
    private val chatDraftRepo: ChatDraftRepo,
) : MessageFeed {
    private var session: Session? = null
    private val current: Session get() = checkNotNull(session)
    private val active = MutableStateFlow(false)

    val chatId: String get() = current.chatId
    val sourceMessageId: String? get() = current.sourceMessageId
    val draft: ChatDraft get() = current.draft
    val isActive: StateFlow<Boolean> = active.asStateFlow()

    fun open(
        chatId: String,
        sourceMessageId: String?,
        owner: CoroutineScope,
        syncMessages: Task0<Unit>,
    ) {
        check(session == null)
        session = Session(
            chatId = chatId,
            sourceMessageId = sourceMessageId,
            draft = chatDraftRepo.open(
                chatId = chatId,
                owner = owner,
                sourceMessageId = sourceMessageId,
            ),
        )
        active
            .flatMapLatest { visible ->
                if (!visible) return@flatMapLatest emptyFlow()
                chatRepo.readOnlyFlow(chatId)
                    .distinctUntilChanged()
                    .flatMapLatest { readOnly ->
                        if (readOnly) emptyFlow() else subscribe(syncMessages)
                    }
            }
            .launchIn(owner)
    }

    override fun setCurrentMessageText(text: String) {
        draft.setText(text)
    }

    override fun getCurrentMessageFlow(): Flow<String> {
        return draft.state.map { it.text }.distinctUntilChanged()
    }

    override fun getMessagesPager(initialMessageId: String?): Flow<PagingData<Message>> {
        return chatRepo.getMessagesPager(
            chatId = chatId,
            initialMessageId = initialMessageId,
            sourceMessageId = current.sourceMessageId,
        )
    }

    override fun onViewActive() {
        active.value = true
    }

    override fun onViewInactive() {
        active.value = false
        flushDraft()
    }

    override fun flushDraft() {
        draft.flush()
    }

    suspend fun sendText() {
        val snapshot = draft.state.value
        if (snapshot.text.isBlank() || isReadOnly()) return
        chatRepo.saveTextMessage(
            message = snapshot.text,
            chatId = chatId,
            replyToMessageId = snapshot.replyQuote?.messageId.takeIf { current.sourceMessageId == null },
            sourceMessageId = current.sourceMessageId,
        )
        draft.sent(snapshot, clearText = true)
    }

    suspend fun sync() {
        if (!isReadOnly()) chatRepo.fetchMessages(chatId, current.sourceMessageId)
    }

    suspend fun markRead(messageId: String) {
        if (!active.value || isReadOnly()) return
        chatRepo.markMessagesReadUpTo(
            chatId = chatId,
            messageId = messageId,
            sourceMessageId = current.sourceMessageId,
        )
    }

    suspend fun isReadOnly(): Boolean = chatRepo.readOnlyFlow(chatId).first()

    private fun subscribe(syncMessages: Task0<Unit>): Flow<Unit> {
        return channelFlow {
            val sourceMessageId = current.sourceMessageId
            if (sourceMessageId == null) launch { chatRepo.setUserOnline() }
            syncMessages.startOnSubscribe().join()
            launch { chatRepo.subscribeToNewMessages(chatId, sourceMessageId) }
            launch { chatRepo.subscribeToEvents(chatId, sourceMessageId) }
        }
    }

    private data class Session(
        val chatId: String,
        val sourceMessageId: String?,
        val draft: ChatDraft,
    )
}

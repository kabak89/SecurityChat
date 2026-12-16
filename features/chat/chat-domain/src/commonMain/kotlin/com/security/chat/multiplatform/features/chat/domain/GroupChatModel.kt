package com.security.chat.multiplatform.features.chat.domain

import androidx.paging.PagingData
import com.security.chat.multiplatform.common.core.domain.BaseModel
import com.security.chat.multiplatform.common.core.domain.ScopedModel
import com.security.chat.multiplatform.common.core.domain.startOnSubscribe
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.features.chat.domain.entity.ChatInfo
import com.security.chat.multiplatform.features.chat.domain.entity.Message
import com.security.chat.multiplatform.features.chat.domain.entity.MessageQuote
import com.security.chat.multiplatform.features.chat.domain.entity.PickedImage
import com.security.chat.multiplatform.features.chat.domain.repo.ChatDraftRepo
import com.security.chat.multiplatform.features.chat.domain.repo.ChatRepo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.kode.remo.Task0
import ru.kode.remo.Task1

public interface GroupChatModel : ScopedModel {
    public val sendImage: Task1<PickedImage, Unit>
    public val sendMessage: Task0<Unit>
    public val syncMessages: Task0<Unit>
    public val deleteMessage: Task1<String, Unit>
    public val markMessagesReadUpTo: Task1<String, Unit>

    public fun setChatId(id: String, initialText: String? = null)
    public fun setCurrentMessageText(text: String)
    public fun getCurrentMessageFlow(): Flow<String>
    public fun getMessagesPager(initialMessageId: String? = null): Flow<PagingData<Message>>
    public fun onViewActive()
    public fun onViewInactive()
    public fun getChatInfoFlow(): Flow<ChatInfo?>
    public fun setReplyQuote(quote: MessageQuote?)
    public fun getReplyQuoteFlow(): Flow<MessageQuote?>
    public fun flushDraft()
}

internal class GroupChatModelImpl(
    private val chatRepo: ChatRepo,
    private val chatDraftRepo: ChatDraftRepo,
    dispatcherProvider: DispatcherProviderInterface,
) : GroupChatModel,
    BaseModel(
        dispatcher = dispatcherProvider.Default,
    ) {

    private val stateFlow: MutableStateFlow<State> = MutableStateFlow(State())
    private lateinit var draft: ChatDraft

    override val sendImage: Task1<PickedImage, Unit> =
        task { photo ->
            val snapshot = draft.state.value
            val chatId = checkNotNull(stateFlow.value.chatId)
            if (chatRepo.readOnlyFlow(chatId).first()) return@task
            val cachedPhoto = chatRepo.copyImageToCache(photo)
            val messageDescriptor = chatRepo.createEncryptedFile(
                file = cachedPhoto,
                chatId = chatId,
            )
            chatRepo.saveImageMessage(
                chatId = chatId,
                message = messageDescriptor,
                replyToMessageId = snapshot.replyQuote?.messageId,
            )
            draft.sent(snapshot, clearText = false)
        }

    override val sendMessage: Task0<Unit> =
        task { ->
            val snapshot = draft.state.value
            if (snapshot.text.isBlank()) return@task

            val chatId = checkNotNull(stateFlow.value.chatId)
            if (chatRepo.readOnlyFlow(chatId).first()) return@task
            chatRepo.saveTextMessage(
                message = snapshot.text,
                chatId = chatId,
                replyToMessageId = snapshot.replyQuote?.messageId,
            )
            draft.sent(snapshot, clearText = true)
        }

    override val syncMessages: Task0<Unit> =
        task { ->
            val chatId = checkNotNull(stateFlow.value.chatId)
            if (chatRepo.readOnlyFlow(chatId).first()) return@task
            chatRepo.fetchMessages(chatId = chatId)
        }

    override val deleteMessage: Task1<String, Unit> =
        task { messageId ->
            val chatId = checkNotNull(stateFlow.value.chatId)
            if (chatRepo.readOnlyFlow(chatId).first()) return@task
            chatRepo.deleteMessage(
                chatId = chatId,
                messageId = messageId,
            )
        }

    override val markMessagesReadUpTo: Task1<String, Unit> =
        task { messageId ->
            val state = stateFlow.value
            val chatId = state.chatId ?: return@task
            if (!state.isActive || chatRepo.readOnlyFlow(chatId).first()) return@task
            chatRepo.markMessagesReadUpTo(chatId = chatId, messageId = messageId)
        }

    override fun onPostStart() {
        super.onPostStart()

        stateFlow
            .map { it.chatId to it.isActive }
            .distinctUntilChanged()
            .flatMapLatest { (chatId, isActive) ->
                if ((chatId != null) && isActive) {
                    chatRepo.readOnlyFlow(chatId)
                        .distinctUntilChanged()
                        .flatMapLatest { readOnly ->
                            if (readOnly) {
                                emptyFlow()
                            } else {
                                channelFlow<Unit> {
                                    launch {
                                        syncMessages.startOnSubscribe().join()
                                        launch { chatRepo.subscribeToNewMessages(chatId) }
                                        launch { chatRepo.subscribeToEvents(chatId) }
                                    }
                                    launch { chatRepo.setUserOnline() }
                                }
                            }
                        }
                } else {
                    emptyFlow()
                }
            }
            .launchIn(scope)
    }

    override fun setChatId(id: String, initialText: String?) {
        if (stateFlow.value.chatId != null) {
            error("Do not change chat id")
        }

        draft = chatDraftRepo.open(id, scope)
        if (initialText != null) draft.appendSharedText(initialText)
        stateFlow.update { it.copy(chatId = id) }
    }

    override fun setCurrentMessageText(text: String) {
        draft.setText(text)
    }

    override fun getCurrentMessageFlow(): Flow<String> {
        return draft.state
            .map { it.text }
            .distinctUntilChanged()
    }

    override fun getMessagesPager(initialMessageId: String?): Flow<PagingData<Message>> {
        return stateFlow
            .map { it.chatId }
            .distinctUntilChanged()
            .filterNotNull()
            .flatMapLatest { chatId ->
                chatRepo.getMessagesPager(chatId = chatId, initialMessageId = initialMessageId)
            }
    }

    override fun onViewActive() {
        stateFlow.update { it.copy(isActive = true) }
    }

    override fun onViewInactive() {
        stateFlow.update { it.copy(isActive = false) }
        draft.flush()
    }

    override fun getChatInfoFlow(): Flow<ChatInfo?> {
        return stateFlow
            .map { it.chatId to it.isActive }
            .distinctUntilChanged()
            .flatMapLatest { (chatId, isActive) ->
                if ((chatId != null) && isActive) {
                    chatRepo.getChatInfoFlow(chatId)
                } else {
                    flowOf(null)
                }
            }
    }

    override fun setReplyQuote(quote: MessageQuote?) {
        draft.setReply(quote)
    }

    override fun getReplyQuoteFlow(): Flow<MessageQuote?> {
        return draft.state.map { it.replyQuote }.distinctUntilChanged()
    }

    override fun flushDraft() {
        draft.flush()
    }

    private data class State(
        val chatId: String? = null,
        val isActive: Boolean = false,
    )
}

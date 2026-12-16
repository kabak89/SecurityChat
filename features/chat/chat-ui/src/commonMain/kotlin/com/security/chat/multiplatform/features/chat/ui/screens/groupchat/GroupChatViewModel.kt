package com.security.chat.multiplatform.features.chat.ui.screens.groupchat

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.filter
import androidx.paging.map
import com.security.chat.multiplatform.common.analytics.Analytics
import com.security.chat.multiplatform.common.core.domain.asLceState
import com.security.chat.multiplatform.common.core.domain.startOnSubscribe
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.core.ui.BaseViewModel
import com.security.chat.multiplatform.common.core.ui.entity.UiLceState
import com.security.chat.multiplatform.common.core.ui.entity.resPrintableText
import com.security.chat.multiplatform.common.core.ui.mappers.toUiLceState
import com.security.chat.multiplatform.common.log.Log
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogContent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogDescriptor
import com.security.chat.multiplatform.features.chat.domain.GroupChatModel
import com.security.chat.multiplatform.features.chat.domain.entity.PickedImage
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.ChatInfoUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.FullscreenImageUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.MessageUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.mapper.groupChatErrorMapper
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.mapper.isNotImageError
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.mapper.messageDeletionErrorMapper
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.mapper.toReplyQuote
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.mapper.toUi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import securitychat.common.localization.generated.resources.common_cancel
import securitychat.common.localization.generated.resources.common_close
import securitychat.common.localization.generated.resources.group_chat_delete_confirm
import securitychat.common.localization.generated.resources.group_chat_delete_confirmation_description
import securitychat.common.localization.generated.resources.group_chat_delete_confirmation_title

internal class GroupChatViewModel(
    private val groupChatModel: GroupChatModel,
    private val analytics: Analytics,
    private val dispatcherProvider: DispatcherProviderInterface,
) : BaseViewModel<GroupChatState, GroupChatEvent>() {

    private val newestVisibleMessageId: MutableStateFlow<String?> = MutableStateFlow(null)

    private val messageJump: MutableStateFlow<MessageJump?> = MutableStateFlow(null)

    internal val messages: Flow<PagingData<MessageUM>> =
        messageJump
            .flatMapLatest { groupChatModel.getMessagesPager(initialMessageId = it?.messageId) }
            .map { pagingData ->
                pagingData
                    .map { it.toUi() }
                    .filter { it !is MessageUM.Nothing }
            }
            .cachedIn(viewModelScope)

    override fun onPostStart() {
        super.onPostStart()

        groupChatModel.getCurrentMessageFlow()
            .onEach { currentMessage ->
                updateState { it.copy(message = currentMessage) }
            }
            .launchIn(viewModelScope)

        groupChatModel.getReplyQuoteFlow()
            .onEach { quote -> updateState { it.copy(replyQuote = quote?.toUi()) } }
            .launchIn(viewModelScope)

        groupChatModel.syncMessages.jobFlow.asLceState().map { it.toUiLceState() }
            .onEach { syncState ->
                updateState { it.copy(syncState = syncState) }
            }
            .launchIn(viewModelScope)

        viewActivable.activeFlow
            .flatMapLatest { active ->
                if (active) newestVisibleMessageId else emptyFlow()
            }
            .filterNotNull()
            .onEach { messageId ->
                groupChatModel.markMessagesReadUpTo.start(messageId).join()
            }
            .launchIn(viewModelScope)

        groupChatModel.sendImage.jobFlow.asLceState()
            .map { it.toUiLceState(::groupChatErrorMapper) }
            .filterIsInstance<UiLceState.Error>()
            .onEach { error ->
                val alertDialogDescriptor = if (error.error.cause.isNotImageError()) {
                    val content = AlertDialogContent(
                        title = error.error.title,
                        message = error.error.description,
                        positiveButtonText = resPrintableText(StringRes.common_close),
                    )
                    AlertDialogDescriptor(
                        content = content,
                        dismissAction = { updateState { it.copy(alertDialogDescriptor = null) } },
                        positiveAction = {
                            updateState { it.copy(alertDialogDescriptor = null) }
                        },
                    )
                } else {
                    val alertDialogContent = AlertDialogContent(
                        title = error.error.title,
                        message = error.error.description,
                        positiveButtonText = resPrintableText(StringRes.common_close),
                    )

                    AlertDialogDescriptor(
                        content = alertDialogContent,
                        positiveAction = { updateState { it.copy(alertDialogDescriptor = null) } },
                        dismissAction = { updateState { it.copy(alertDialogDescriptor = null) } },
                    )
                }
                updateState { it.copy(alertDialogDescriptor = alertDialogDescriptor) }
            }
            .launchIn(viewModelScope)

        groupChatModel.deleteMessage.jobFlow.asLceState()
            .map { it.toUiLceState(::messageDeletionErrorMapper) }
            .onEach { deletionState ->
                when (deletionState) {
                    is UiLceState.Error -> updateState {
                        it.copy(
                            deletingMessageId = null,
                            alertDialogDescriptor = AlertDialogDescriptor(
                                content = AlertDialogContent(
                                    title = deletionState.error.title,
                                    message = deletionState.error.description,
                                    positiveButtonText = resPrintableText(StringRes.common_close),
                                ),
                                positiveAction = ::dismissMessageDialog,
                                dismissAction = ::dismissMessageDialog,
                            ),
                        )
                    }

                    UiLceState.Ready -> updateState {
                        it.copy(
                            deletingMessageId = null,
                            fullscreenImage = it.fullscreenImage.takeUnless { image ->
                                image?.messageId == it.deletingMessageId
                            },
                        )
                    }

                    UiLceState.Loading, UiLceState.NotStarted -> Unit
                }
            }
            .launchIn(viewModelScope)

        groupChatModel.getChatInfoFlow()
            .filterNotNull()
            .onEach { chatInfo ->
                val chatInfoUM = chatInfo.toUi()
                updateState {
                    if (chatInfoUM.isReadOnly) {
                        it.copy(
                            chatInfo = chatInfoUM,
                            messageMenuId = null,
                            alertDialogDescriptor = null,
                        )
                    } else {
                        it.copy(chatInfo = chatInfoUM)
                    }
                }
            }
            .flowOn(dispatcherProvider.Default)
            .launchIn(viewModelScope)
    }

    override fun onViewActive() {
        groupChatModel.onViewActive()
        super.onViewActive()
    }

    override fun onViewInactive() {
        groupChatModel.onViewInactive()
        super.onViewInactive()
    }

    override fun createInitialState(): GroupChatState {
        return GroupChatState(
            message = "",
            syncState = UiLceState.NotStarted,
            alertDialogDescriptor = null,
            fullscreenImage = null,
            chatInfo = ChatInfoUM.empty(),
            messageMenuId = null,
            deletingMessageId = null,
        )
    }

    fun onNewestVisibleMessageChanged(messageId: String?) {
        newestVisibleMessageId.value = messageId
    }

    fun onMessageEdited(newText: String) {
        if (currentViewState.chatInfo.isReadOnly) return
        groupChatModel.setCurrentMessageText(text = newText)
    }

    fun onImagePicked(photo: PickedImage) {
        if (currentViewState.chatInfo.isReadOnly) return
        analytics.logEvent("chat_image_sent")
        groupChatModel.sendImage.startOnSubscribe(photo)
    }

    fun onSendMessageClicked() {
        if (currentViewState.chatInfo.isReadOnly) return
        analytics.logEvent("chat_message_sent")
        //TODO startOnSubscribe()
        groupChatModel.sendMessage.start()
    }

    fun onSyncClicked() {
        if (currentViewState.chatInfo.isReadOnly) return
        groupChatModel.syncMessages.startOnSubscribe()
    }

    fun onImageClicked(message: MessageUM) {
        analytics.logEvent("image_clicked")

        val filePath = when (message) {
            is MessageUM.Incoming.Text,
            is MessageUM.Nothing,
            is MessageUM.Outgoing.Text,
                -> {
                Log.e("not image message: ${message::class}")
                return
            }

            is MessageUM.Incoming.Image -> message.filePath
            is MessageUM.Outgoing.Image -> message.filePath
        }

        updateState {
            it.copy(
                messageMenuId = null,
                fullscreenImage = FullscreenImageUM(
                    messageId = message.id,
                    filePath = filePath,
                ),
            )
        }
    }

    fun onFullscreenImageDismissed() {
        updateState { it.copy(fullscreenImage = null) }
    }

    fun onMessageClicked(message: MessageUM) {
        if (currentViewState.chatInfo.isReadOnly) return
        if (message is MessageUM.Outgoing && currentViewState.deletingMessageId != null) return
        updateState { it.copy(messageMenuId = message.id) }
    }

    fun onMessageMenuDismissed() {
        updateState { it.copy(messageMenuId = null) }
    }

    fun onDeleteMessageClicked() {
        if (currentViewState.chatInfo.isReadOnly) return
        val messageId = currentViewState.messageMenuId ?: return
        if (currentViewState.deletingMessageId != null) return
        updateState {
            it.copy(
                messageMenuId = null,
                alertDialogDescriptor = AlertDialogDescriptor(
                    content = deleteMessageDialogContent(),
                    positiveAction = { confirmMessageDeletion(messageId) },
                    negativeAction = ::dismissMessageDialog,
                    dismissAction = ::dismissMessageDialog,
                ),
            )
        }
    }

    fun onReplyClicked(message: MessageUM) {
        if (currentViewState.chatInfo.isReadOnly) return
        updateState { it.copy(messageMenuId = null) }
        groupChatModel.setReplyQuote(message.toReplyQuote())
    }

    fun onCancelReplyClicked() {
        groupChatModel.setReplyQuote(null)
    }

    fun loadMessagesAround(messageId: String) {
        messageJump.value = MessageJump(messageId)
    }

    private fun confirmMessageDeletion(messageId: String) {
        if (currentViewState.chatInfo.isReadOnly) return
        if (currentViewState.deletingMessageId != null) return
        updateState { it.copy(alertDialogDescriptor = null, deletingMessageId = messageId) }
        groupChatModel.deleteMessage.startOnSubscribe(messageId)
    }

    private fun dismissMessageDialog() {
        updateState { it.copy(alertDialogDescriptor = null) }
    }

    private class MessageJump(val messageId: String)
}

internal fun deleteMessageDialogContent(): AlertDialogContent =
    AlertDialogContent(
        title = resPrintableText(StringRes.group_chat_delete_confirmation_title),
        message = resPrintableText(StringRes.group_chat_delete_confirmation_description),
        positiveButtonText = resPrintableText(StringRes.group_chat_delete_confirm),
        negativeButtonText = resPrintableText(StringRes.common_cancel),
    )

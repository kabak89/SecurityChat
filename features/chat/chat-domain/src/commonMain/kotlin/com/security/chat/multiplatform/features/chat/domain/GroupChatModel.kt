package com.security.chat.multiplatform.features.chat.domain

import com.security.chat.multiplatform.common.core.domain.BaseModel
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.features.chat.domain.entity.ChatInfo
import com.security.chat.multiplatform.features.chat.domain.entity.CommentSummary
import com.security.chat.multiplatform.features.chat.domain.entity.FailedComment
import com.security.chat.multiplatform.features.chat.domain.entity.MessageQuote
import com.security.chat.multiplatform.features.chat.domain.entity.PickedImage
import com.security.chat.multiplatform.features.chat.domain.repo.ChatRepo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import ru.kode.remo.Task0
import ru.kode.remo.Task1

public interface GroupChatModel : MessageFeedModel {
    public val sendImage: Task1<PickedImage, Unit>
    public val deleteMessage: Task1<String, Unit>

    public fun setChatId(id: String, initialText: String? = null)
    public fun getChatInfoFlow(): Flow<ChatInfo?>
    public fun setReplyQuote(quote: MessageQuote?)
    public fun getReplyQuoteFlow(): Flow<MessageQuote?>
    public fun commentSummaries(): Flow<Map<String, CommentSummary>>
    public fun failedComment(): Flow<FailedComment?>
    public suspend fun dismissFailedComment(messageId: String)
}

internal class GroupChatModelImpl(
    private val chatRepo: ChatRepo,
    private val feed: MessageFeedImpl,
    dispatcherProvider: DispatcherProviderInterface,
) : BaseModel(dispatcherProvider.Default), GroupChatModel, MessageFeed by feed {
    override val sendMessage: Task0<Unit> = task { -> feed.sendText() }
    override val syncMessages: Task0<Unit> = task { -> feed.sync() }
    override val markMessagesReadUpTo: Task1<String, Unit> =
        task { messageId -> feed.markRead(messageId) }

    override val sendImage: Task1<PickedImage, Unit> =
        task { photo ->
            val snapshot = feed.draft.state.value
            val chatId = feed.chatId
            if (feed.isReadOnly()) return@task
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
            feed.draft.sent(snapshot, clearText = false)
        }

    override val deleteMessage: Task1<String, Unit> =
        task { messageId ->
            if (feed.isReadOnly()) return@task
            chatRepo.deleteMessage(chatId = feed.chatId, messageId = messageId)
        }

    override fun setChatId(id: String, initialText: String?) {
        feed.open(chatId = id, sourceMessageId = null, owner = scope, syncMessages = syncMessages)
        if (initialText != null) feed.draft.appendSharedText(initialText)
    }

    override fun getChatInfoFlow(): Flow<ChatInfo?> {
        return feed.isActive.flatMapLatest { active ->
            if (active) chatRepo.getChatInfoFlow(feed.chatId) else flowOf(null)
        }
    }

    override fun setReplyQuote(quote: MessageQuote?) {
        feed.draft.setReply(quote)
    }

    override fun getReplyQuoteFlow(): Flow<MessageQuote?> {
        return feed.draft.state.map { it.replyQuote }.distinctUntilChanged()
    }

    override fun commentSummaries(): Flow<Map<String, CommentSummary>> {
        return chatRepo.commentSummaries(feed.chatId)
    }

    override fun failedComment(): Flow<FailedComment?> = chatRepo.failedComment(feed.chatId)

    override suspend fun dismissFailedComment(messageId: String) {
        chatRepo.dismissFailedComment(messageId)
    }
}

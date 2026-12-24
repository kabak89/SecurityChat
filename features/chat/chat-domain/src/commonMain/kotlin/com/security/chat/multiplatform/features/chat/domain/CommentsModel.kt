package com.security.chat.multiplatform.features.chat.domain

import com.security.chat.multiplatform.common.core.domain.BaseModel
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.features.chat.domain.entity.CommentSource
import com.security.chat.multiplatform.features.chat.domain.repo.ChatRepo
import kotlinx.coroutines.flow.Flow
import ru.kode.remo.Task0
import ru.kode.remo.Task1

public interface CommentsModel : MessageFeedModel {
    public fun setSource(chatId: String, sourceMessageId: String)
    public fun commentSource(): Flow<CommentSource?>
    public fun readOnlyFlow(): Flow<Boolean>
}

internal class CommentsModelImpl(
    private val chatRepo: ChatRepo,
    private val feed: MessageFeedImpl,
    dispatcherProvider: DispatcherProviderInterface,
) : BaseModel(dispatcherProvider.Default), CommentsModel, MessageFeed by feed {
    override val sendMessage: Task0<Unit> = task { -> feed.sendText() }
    override val syncMessages: Task0<Unit> = task { -> feed.sync() }
    override val markMessagesReadUpTo: Task1<String, Unit> =
        task { messageId -> feed.markRead(messageId) }

    override fun setSource(chatId: String, sourceMessageId: String) {
        feed.open(
            chatId = chatId,
            sourceMessageId = sourceMessageId,
            owner = scope,
            syncMessages = syncMessages,
        )
    }

    override fun commentSource(): Flow<CommentSource?> {
        return chatRepo.commentSource(feed.chatId, checkNotNull(feed.sourceMessageId))
    }

    override fun readOnlyFlow(): Flow<Boolean> = chatRepo.readOnlyFlow(feed.chatId)
}

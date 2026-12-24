package com.security.chat.multiplatform.features.chat.data.common

import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.Status

public suspend fun ChatStorage.canSendComment(message: MessageSM): Boolean {
    val sourceId = message.sourceMessageId ?: return true
    val source = getMessage(message.chatId, sourceId) ?: return false
    if (source.sourceMessageId != null || source.authorId != message.sourceAuthorId) return false
    if (source.authorId != message.authorId) return true
    if (source.recipients.any { it.status == Status.Created }) return false
    return !isMessageDeletionPending(
        chatId = source.chatId,
        messageId = source.id,
        authorId = source.authorId,
    )
}

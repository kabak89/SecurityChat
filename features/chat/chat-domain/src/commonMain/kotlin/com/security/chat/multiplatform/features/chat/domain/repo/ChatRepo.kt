package com.security.chat.multiplatform.features.chat.domain.repo

import androidx.paging.PagingData
import com.security.chat.multiplatform.features.chat.domain.entity.ChatInfo
import com.security.chat.multiplatform.features.chat.domain.entity.CommentSource
import com.security.chat.multiplatform.features.chat.domain.entity.CommentSummary
import com.security.chat.multiplatform.features.chat.domain.entity.FailedComment
import com.security.chat.multiplatform.features.chat.domain.entity.FileDescriptor
import com.security.chat.multiplatform.features.chat.domain.entity.ImageMessageDescriptor
import com.security.chat.multiplatform.features.chat.domain.entity.Message
import com.security.chat.multiplatform.features.chat.domain.entity.PickedImage
import kotlinx.coroutines.flow.Flow

public interface ChatRepo {

    public suspend fun saveTextMessage(
        message: String,
        chatId: String,
        replyToMessageId: String? = null,
        sourceMessageId: String? = null,
    )

    public suspend fun saveImageMessage(
        chatId: String,
        message: ImageMessageDescriptor,
        replyToMessageId: String? = null,
    )

    public suspend fun markMessagesReadUpTo(
        chatId: String,
        messageId: String,
        sourceMessageId: String? = null,
    )

    public suspend fun fetchMessages(
        chatId: String,
        sourceMessageId: String? = null,
    )

    public fun getMessagesPager(
        chatId: String,
        initialMessageId: String? = null,
        sourceMessageId: String? = null,
    ): Flow<PagingData<Message>>

    public suspend fun subscribeToNewMessages(chatId: String, sourceMessageId: String? = null)
    public suspend fun subscribeToEvents(chatId: String, sourceMessageId: String? = null)
    public suspend fun setUserOnline()

    public suspend fun copyImageToCache(image: PickedImage): FileDescriptor

    public suspend fun createEncryptedFile(
        file: FileDescriptor,
        chatId: String,
    ): ImageMessageDescriptor

    public fun getChatInfoFlow(chatId: String): Flow<ChatInfo?>

    public suspend fun deleteMessage(chatId: String, messageId: String)
    public fun commentSummaries(chatId: String): Flow<Map<String, CommentSummary>>
    public fun commentSource(chatId: String, messageId: String): Flow<CommentSource?>
    public fun readOnlyFlow(chatId: String): Flow<Boolean>
    public fun failedComment(chatId: String): Flow<FailedComment?>
    public suspend fun dismissFailedComment(messageId: String)
}

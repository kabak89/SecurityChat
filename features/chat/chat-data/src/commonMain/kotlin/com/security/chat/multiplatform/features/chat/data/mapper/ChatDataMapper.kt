package com.security.chat.multiplatform.features.chat.data.mapper

import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageRecipientSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.Status
import com.security.chat.multiplatform.features.chat.domain.entity.Message
import com.security.chat.multiplatform.features.chat.domain.entity.MessageAuthor
import com.security.chat.multiplatform.features.chat.domain.entity.MessageDirection
import com.security.chat.multiplatform.features.chat.domain.entity.MessageQuote
import com.security.chat.multiplatform.features.chat.domain.entity.MessageRecipient
import com.security.chat.multiplatform.features.chat.domain.entity.MessageStatus
import kotlin.uuid.Uuid

internal fun MessageSM.toDomain(
    appOwnerId: String,
    author: MessageAuthor,
    imagesDirectoryPath: String,
    quotedMessage: MessageSM? = null,
): Message {
    val direction = if (authorId == appOwnerId) {
        MessageDirection.Outgoing
    } else {
        MessageDirection.Incoming
    }

    val status = when (direction) {
        MessageDirection.Incoming -> recipients.firstOrNull { it.userId == appOwnerId }?.status
            ?: Status.ReceivedByReceiver

        MessageDirection.Outgoing -> recipients
            .filter { it.userId != authorId }
            .minByOrNull { it.status.ordinal }
            ?.status
            ?: if (recipients.any { it.status == Status.Created }) Status.Created else Status.Sent
    }
    val domainRecipients = recipients.map {
        MessageRecipient(userId = it.userId, status = it.status.toDomain())
    }

    val quote = quotedMessage?.toQuote(imagesDirectoryPath)
    return when (this) {
        is MessageSM.Text -> Message.Text(
            id = id,
            author = author,
            timestamp = timestamp,
            direction = direction,
            recipients = domainRecipients,
            status = status.toDomain(),
            quote = quote,
            text = text,
        )

        is MessageSM.Image -> Message.Image(
            id = id,
            author = author,
            timestamp = timestamp,
            direction = direction,
            recipients = domainRecipients,
            status = status.toDomain(),
            quote = quote,
            filePath = if (isDownloaded) "$imagesDirectoryPath/$fileId" else null,
        )
    }
}

internal fun MessageSM.toQuote(imagesDirectoryPath: String): MessageQuote? {
    return when (this) {
        is MessageSM.Text -> MessageQuote.Text(messageId = id, text = text)
        is MessageSM.Image -> if (isDownloaded) {
            MessageQuote.Image(messageId = id, filePath = "$imagesDirectoryPath/$fileId")
        } else {
            null
        }
    }
}

internal fun outgoingTextMessage(
    chatId: String,
    authorId: String,
    recipientIds: List<String>,
    text: String,
    timestamp: Long,
    replyToMessageId: String?,
): MessageSM.Text {
    return MessageSM.Text(
        id = Uuid.random().toString(),
        chatId = chatId,
        authorId = authorId,
        recipients = recipientIds.map { MessageRecipientSM(userId = it, status = Status.Created) },
        text = text,
        timestamp = timestamp,
        replyToMessageId = replyToMessageId,
    )
}

private fun Status.toDomain(): MessageStatus {
    return when (this) {
        Status.Created -> MessageStatus.Created
        Status.Sent -> MessageStatus.Sent
        Status.ReceivedByReceiver -> MessageStatus.ReceivedByReceiver
        Status.Read -> MessageStatus.Read
    }
}

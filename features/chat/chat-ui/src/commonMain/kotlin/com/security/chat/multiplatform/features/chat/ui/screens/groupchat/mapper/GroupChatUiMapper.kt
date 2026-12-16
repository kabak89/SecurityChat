package com.security.chat.multiplatform.features.chat.ui.screens.groupchat.mapper

import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.entity.resPrintableText
import com.security.chat.multiplatform.features.chat.domain.entity.ChatInfo
import com.security.chat.multiplatform.features.chat.domain.entity.Message
import com.security.chat.multiplatform.features.chat.domain.entity.MessageDirection
import com.security.chat.multiplatform.features.chat.domain.entity.MessageQuote
import com.security.chat.multiplatform.features.chat.domain.entity.MessageStatus
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.ChatInfoUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.MessageQuoteUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.MessageStatusUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.MessageUM
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.byUnicodePattern
import kotlinx.datetime.toLocalDateTime
import securitychat.common.localization.generated.resources.chat_online_members_template
import securitychat.common.localization.generated.resources.group_chat_read_only
import kotlin.time.Clock
import kotlin.time.Instant

private val fullDatetimeFormat = LocalDateTime.Format {
    byUnicodePattern("dd-MM-yyyy HH:mm")
}

private val middleDatetimeFormat = LocalDateTime.Format {
    byUnicodePattern("dd-MM HH:mm")
}

private val shortTimeFormat = LocalDateTime.Format {
    byUnicodePattern("HH:mm")
}

internal fun Message.toUi(): MessageUM {
    val timestampInstant = Instant.fromEpochMilliseconds(timestamp)
    val timestampDatetime = timestampInstant.toLocalDateTime(TimeZone.currentSystemDefault())
    val now = Clock.System.now()
    val nowDatetime = now.toLocalDateTime(TimeZone.currentSystemDefault())

    val datetimeText = when {
        nowDatetime.dayOfYear == timestampDatetime.dayOfYear &&
                nowDatetime.year == timestampDatetime.year -> {
            timestampDatetime.format(shortTimeFormat)
        }

        nowDatetime.year == timestampDatetime.year -> timestampDatetime.format(middleDatetimeFormat)

        else -> timestampDatetime.format(fullDatetimeFormat)
    }

    return when (this) {
        is Message.Text -> when (direction) {
            MessageDirection.Incoming -> MessageUM.Incoming.Text(
                id = id,
                text = text,
                datetimeText = datetimeText,
                senderName = author.name,
                quote = quote?.toUi(),
            )

            MessageDirection.Outgoing -> MessageUM.Outgoing.Text(
                id = id,
                text = text,
                datetimeText = datetimeText,
                status = status.toUi(),
                quote = quote?.toUi(),
            )
        }

        is Message.Image -> when (direction) {
            MessageDirection.Incoming -> {
                val localFilePath = filePath

                if (localFilePath == null) {
                    return MessageUM.Nothing(
                        id = id,
                        text = "",
                        datetimeText = datetimeText,
                    )
                }

                MessageUM.Incoming.Image(
                    id = id,
                    text = "image",
                    datetimeText = datetimeText,
                    filePath = localFilePath,
                    senderName = author.name,
                    quote = quote?.toUi(),
                )
            }

            MessageDirection.Outgoing -> {
                val localFilePath = filePath

                if (localFilePath == null) {
                    return MessageUM.Nothing(
                        id = id,
                        text = "",
                        datetimeText = datetimeText,
                    )
                }

                MessageUM.Outgoing.Image(
                    id = id,
                    text = "image",
                    datetimeText = datetimeText,
                    filePath = localFilePath,
                    status = status.toUi(),
                    quote = quote?.toUi(),
                )
            }
        }
    }
}

internal fun ChatInfo.toUi(): ChatInfoUM {
    if (isReadOnly) {
        return ChatInfoUM(
            text = resPrintableText(StringRes.group_chat_read_only),
            isReadOnly = true,
        )
    }
    return ChatInfoUM(
        text = resPrintableText(
            StringRes.chat_online_members_template,
            this.onlineCount,
            this.totalMembersCount,
        ),
        isReadOnly = false,
    )
}

internal fun MessageQuote.toUi(): MessageQuoteUM {
    return when (this) {
        is MessageQuote.Text -> MessageQuoteUM.Text(messageId = messageId, text = text)
        is MessageQuote.Image -> MessageQuoteUM.Image(messageId = messageId, filePath = filePath)
    }
}

internal fun MessageUM.toReplyQuote(): MessageQuote? {
    return when (this) {
        is MessageUM.Incoming.Text, is MessageUM.Outgoing.Text ->
            MessageQuote.Text(messageId = id, text = text)

        is MessageUM.Incoming.Image -> MessageQuote.Image(messageId = id, filePath = filePath)
        is MessageUM.Outgoing.Image -> MessageQuote.Image(messageId = id, filePath = filePath)
        is MessageUM.Nothing -> null
    }
}

private fun MessageStatus.toUi(): MessageStatusUM {
    return when (this) {
        MessageStatus.Created -> MessageStatusUM.Created
        MessageStatus.Sent -> MessageStatusUM.Sent
        MessageStatus.ReceivedByReceiver -> MessageStatusUM.Received
        MessageStatus.Read -> MessageStatusUM.Read
    }
}

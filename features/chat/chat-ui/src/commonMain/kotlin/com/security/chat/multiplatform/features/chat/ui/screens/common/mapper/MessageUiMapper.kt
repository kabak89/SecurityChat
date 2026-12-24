package com.security.chat.multiplatform.features.chat.ui.screens.common.mapper

import com.security.chat.multiplatform.features.chat.domain.entity.Message
import com.security.chat.multiplatform.features.chat.domain.entity.MessageDirection
import com.security.chat.multiplatform.features.chat.domain.entity.MessageQuote
import com.security.chat.multiplatform.features.chat.domain.entity.MessageStatus
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageQuoteUM
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageStatusUM
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageUM
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format
import kotlinx.datetime.format.byUnicodePattern
import kotlinx.datetime.toLocalDateTime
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
                sourceMessageId = sourceMessageId,
                id = id,
                text = text,
                datetimeText = datetimeText,
                senderName = author.name,
                quote = quote?.toUi(),
            )

            MessageDirection.Outgoing -> MessageUM.Outgoing.Text(
                sourceMessageId = sourceMessageId,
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

internal fun MessageQuote.toUi(): MessageQuoteUM {
    return when (this) {
        is MessageQuote.Text -> MessageQuoteUM.Text(messageId = messageId, text = text)
        is MessageQuote.Image -> MessageQuoteUM.Image(messageId = messageId, filePath = filePath)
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

package com.security.chat.multiplatform.features.chat.domain.entity

public sealed interface Message {

    public val id: String
    public val sourceMessageId: String? get() = null
    public val author: MessageAuthor
    public val timestamp: Long
    public val direction: MessageDirection
    public val recipients: List<MessageRecipient>
    public val status: MessageStatus
    public val quote: MessageQuote?

    public value class Text(
        override val sourceMessageId: String?,
        override val id: String,
        override val author: MessageAuthor,
        override val timestamp: Long,
        override val direction: MessageDirection,
        override val recipients: List<MessageRecipient>,
        override val status: MessageStatus,
        val text: String,
        override val quote: MessageQuote? = null,
    ) : Message

    public value class Image(
        override val id: String,
        override val author: MessageAuthor,
        override val timestamp: Long,
        override val direction: MessageDirection,
        override val recipients: List<MessageRecipient>,
        override val status: MessageStatus,
        val filePath: String?,
        override val quote: MessageQuote? = null,
    ) : Message
}

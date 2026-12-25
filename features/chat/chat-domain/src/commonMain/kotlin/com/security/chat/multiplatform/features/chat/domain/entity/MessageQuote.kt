package com.security.chat.multiplatform.features.chat.domain.entity

public sealed interface MessageQuote {
    public val messageId: String

    public value class Text(override val messageId: String, val text: String) : MessageQuote
    public value class Image(override val messageId: String, val filePath: String) : MessageQuote
}

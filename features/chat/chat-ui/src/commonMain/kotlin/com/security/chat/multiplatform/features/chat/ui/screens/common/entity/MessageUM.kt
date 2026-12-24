package com.security.chat.multiplatform.features.chat.ui.screens.common.entity

import androidx.compose.runtime.Immutable

internal sealed interface MessageUM : ItemWithId {

    override val id: String
    val sourceMessageId: String? get() = null
    val text: String
    val datetimeText: String
    val quote: MessageQuoteUM? get() = null

    sealed interface Outgoing : MessageUM {
        override val id: String

        @Immutable
        data class Text(
            override val sourceMessageId: String?,
            override val id: String,
            override val text: String,
            override val datetimeText: String,
            val status: MessageStatusUM,
            override val quote: MessageQuoteUM? = null,
        ) : Outgoing

        @Immutable
        data class Image(
            override val id: String,
            override val text: String,
            override val datetimeText: String,
            val filePath: String,
            val status: MessageStatusUM,
            override val quote: MessageQuoteUM? = null,
        ) : Outgoing
    }

    sealed interface Incoming : MessageUM {
        override val id: String
        val senderName: String

        @Immutable
        data class Text(
            override val sourceMessageId: String?,
            override val id: String,
            override val text: String,
            override val datetimeText: String,
            override val senderName: String,
            override val quote: MessageQuoteUM? = null,
        ) : Incoming

        @Immutable
        data class Image(
            override val id: String,
            override val text: String,
            override val datetimeText: String,
            override val senderName: String,
            val filePath: String,
            override val quote: MessageQuoteUM? = null,
        ) : Incoming
    }

    @Immutable
    data class Nothing(
        override val id: String,
        override val text: String,
        override val datetimeText: String,
    ) : MessageUM
}

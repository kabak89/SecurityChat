package com.security.chat.multiplatform.features.chat.data.storage.entity

import kotlinx.serialization.Serializable

@Serializable
public data class ChatDraftSM(
    val text: String,
    val replyToMessageId: String?,
)

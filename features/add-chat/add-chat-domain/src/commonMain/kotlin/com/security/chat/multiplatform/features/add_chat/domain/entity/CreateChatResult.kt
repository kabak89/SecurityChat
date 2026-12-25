package com.security.chat.multiplatform.features.add_chat.domain.entity

public sealed interface CreateChatResult {
    public value class PersonalChatCreated(
        val id: String,
    ) : CreateChatResult

    public value class GroupChatCreated(
        val id: String,
    ) : CreateChatResult
}

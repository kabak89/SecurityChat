package com.security.chat.multiplatform.features.chat_info.domain.entity

public data class ChatInfo(
    val authorId: String,
    val members: List<ChatMember>,
    val canManageMembers: Boolean,
    val isReadOnly: Boolean,
)

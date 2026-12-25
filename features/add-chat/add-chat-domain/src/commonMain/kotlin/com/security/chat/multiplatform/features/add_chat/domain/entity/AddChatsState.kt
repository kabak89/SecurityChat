package com.security.chat.multiplatform.features.add_chat.domain.entity

public value class AddChatsState(
    val personalChatUsername: String,
    val groupChatUsername: String,
    val chatMembers: List<ChatMember>,
)

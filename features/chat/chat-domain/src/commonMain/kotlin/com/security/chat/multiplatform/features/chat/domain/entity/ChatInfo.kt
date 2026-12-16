package com.security.chat.multiplatform.features.chat.domain.entity

public data class ChatInfo(
    val totalMembersCount: Int,
    val onlineCount: Int,
    val isReadOnly: Boolean,
)

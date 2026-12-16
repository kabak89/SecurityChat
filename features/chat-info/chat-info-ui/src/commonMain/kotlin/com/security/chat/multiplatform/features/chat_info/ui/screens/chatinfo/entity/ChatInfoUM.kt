package com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo.entity

import androidx.compose.runtime.Immutable

@Immutable
internal data class ChatInfoUM(
    val canManageMembers: Boolean,
    val members: List<ChatMemberUM>,
    val isReadOnly: Boolean,
)

@Immutable
internal data class ChatMemberUM(
    val id: String,
    val username: String,
    val isAuthor: Boolean,
)
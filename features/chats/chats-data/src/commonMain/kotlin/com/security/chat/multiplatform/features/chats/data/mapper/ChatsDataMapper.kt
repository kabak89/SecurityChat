package com.security.chat.multiplatform.features.chats.data.mapper

import com.security.chat.multiplatform.features.chats.data.storage.entity.ChatSM
import com.security.chat.multiplatform.features.chats.domain.entity.Chat
import com.security.chat.multiplatform.features.chats.domain.entity.ChatMember

internal fun ChatSM.GroupChat.toDomain(
    members: List<ChatMember>,
    author: ChatMember,
): Chat {
    return Chat(
        id = id,
        author = author,
        members = members,
        unreadCount = 0L,
        isReadOnly = isReadOnly,
    )
}

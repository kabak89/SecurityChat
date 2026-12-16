package com.security.chat.multiplatform.features.chats.data.storage.entity

public sealed interface ChatSM {
    public val id: String

    public data class GroupChat(
        override val id: String,
        val authorId: String,
        val members: List<String>,
        val isReadOnly: Boolean,
        val membershipVersion: Long,
    ) : ChatSM {
        public fun isActiveMember(userId: String): Boolean {
            return !isReadOnly && (userId == authorId || userId in members)
        }
    }
}

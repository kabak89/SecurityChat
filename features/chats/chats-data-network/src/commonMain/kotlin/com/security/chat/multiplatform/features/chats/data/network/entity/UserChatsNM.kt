package com.security.chat.multiplatform.features.chats.data.network.entity

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public data class UserChatsNM(
    @SerialName("groupChats") val groupChats: List<ChatInfoNM>,
    @SerialName("removedGroupChatIds") val removedGroupChatIds: List<String>?,
)

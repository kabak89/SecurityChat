package com.security.chat.multiplatform.features.chat.data.network.entity.network

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
public class ImageMessageRequest(
    @SerialName("id") override val id: String,
    @SerialName("chatId") override val chatId: String,
    @SerialName("membershipVersion") override val membershipVersion: Long?,
    @SerialName("timestamp") override val timestamp: Long,
    @SerialName("recipients") override val recipients: List<RecipientCiphertext>,
    @SerialName("fileId") public val fileId: String,
    @SerialName("replyToMessageId") override val replyToMessageId: String?,
) : BaseMessageRequest

package com.security.chat.multiplatform.features.push.domain.entity

public value class NotificationInfo(
    public val title: String,
    public val messages: List<String>,
) {
    public val description: String
        get() = messages.joinToString(separator = "\n")
}

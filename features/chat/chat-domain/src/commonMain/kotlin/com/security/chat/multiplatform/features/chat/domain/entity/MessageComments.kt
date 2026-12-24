package com.security.chat.multiplatform.features.chat.domain.entity

public data class CommentSummary(val count: Long, val hasUnread: Boolean)

public data class CommentSource(val text: String?)

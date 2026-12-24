package com.security.chat.multiplatform.features.chat.domain.repo

import com.security.chat.multiplatform.features.chat.domain.ChatDraft
import kotlinx.coroutines.CoroutineScope

public interface ChatDraftRepo {
    public fun open(
        chatId: String,
        owner: CoroutineScope,
        sourceMessageId: String? = null,
    ): ChatDraft

    public suspend fun removeThread(chatId: String, sourceMessageId: String)
    public suspend fun clearAll()
}

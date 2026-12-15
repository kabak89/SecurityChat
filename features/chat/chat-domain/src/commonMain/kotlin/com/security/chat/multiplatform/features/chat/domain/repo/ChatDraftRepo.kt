package com.security.chat.multiplatform.features.chat.domain.repo

import com.security.chat.multiplatform.features.chat.domain.ChatDraft
import kotlinx.coroutines.CoroutineScope

public interface ChatDraftRepo {
    public fun open(chatId: String, owner: CoroutineScope): ChatDraft
    public suspend fun clearAll()
}

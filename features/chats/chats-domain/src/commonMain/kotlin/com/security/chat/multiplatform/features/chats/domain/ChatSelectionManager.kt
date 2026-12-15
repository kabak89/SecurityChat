package com.security.chat.multiplatform.features.chats.domain

import kotlinx.coroutines.flow.StateFlow

public interface ChatSelectionManager {
    public val selectedChatId: StateFlow<String?>
}

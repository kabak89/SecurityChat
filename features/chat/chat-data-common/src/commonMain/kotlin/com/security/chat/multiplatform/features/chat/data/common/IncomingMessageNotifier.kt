package com.security.chat.multiplatform.features.chat.data.common

import com.github.michaelbull.result.coroutines.runSuspendCatching
import com.github.michaelbull.result.onErr
import com.security.chat.multiplatform.common.log.Log
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM

public fun interface IncomingMessageNotifier {
    public suspend fun notify(chatId: String, sourceMessageId: String?)
}

/** Only the transaction that inserted an incoming message owns its notification. */
internal suspend fun IncomingMessageNotifier.notifyInserted(
    messages: List<MessageSM>,
    userId: String,
) {
    messages.asSequence()
        .filter { it.authorId != userId }
        .distinctBy { it.chatId to it.sourceMessageId }
        .forEach { message ->
            runSuspendCatching { notify(message.chatId, message.sourceMessageId) }
                .onErr { Log.e(it, "Could not show incoming message notification") }
        }
}

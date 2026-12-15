package com.security.chat.multiplatform.features.chat.data

import com.security.chat.multiplatform.common.core.time.TimeProvider
import com.security.chat.multiplatform.features.chat.data.common.OutgoingMessageScheduler
import com.security.chat.multiplatform.features.chat.data.mapper.outgoingTextMessage
import com.security.chat.multiplatform.features.chats.data.storage.ChatsStorage
import com.security.chat.multiplatform.features.user.data.storage.UserStorage
import com.security.chat.multiplatform.features.users.data.storage.UsersStorage

public class DirectMessageSender(
    private val userStorage: UserStorage,
    private val usersStorage: UsersStorage,
    private val chatsStorage: ChatsStorage,
    private val scheduler: OutgoingMessageScheduler,
    private val timeProvider: TimeProvider,
) {
    public suspend fun prepare(username: String, text: String): DirectMessage? {
        if (username.isBlank() || text.isBlank()) return null
        val senderId = userStorage.getUserId() ?: return null
        if (!userStorage.getIsOnboardingPassed()) return null
        val name = username.trim()
        val recipientId = usersStorage.findUniqueUserId(name) ?: return null
        val chatId = chatsStorage.findDirectChatId(senderId, recipientId) ?: return null
        return DirectMessage(
            chatId = chatId,
            senderId = senderId,
            recipientId = recipientId,
            username = name,
            text = text,
        )
    }

    public suspend fun sendConfirmed(message: DirectMessage): Boolean {
        if (prepare(message.username, message.text) != message) return false
        scheduler.saveAndSchedule(
            outgoingTextMessage(
                chatId = message.chatId,
                authorId = message.senderId,
                recipientIds = listOf(message.senderId, message.recipientId),
                text = message.text,
                timestamp = timeProvider.now().toEpochMilliseconds(),
                replyToMessageId = null,
            ),
        )
        return true
    }
}

public data class DirectMessage(
    val chatId: String,
    val senderId: String,
    val recipientId: String,
    val username: String,
    val text: String,
)

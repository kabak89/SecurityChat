package com.security.chat.multiplatform.features.push.data

import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chats.data.common.ChatsDataHelper
import com.security.chat.multiplatform.features.push.data.storage.PushStorage
import com.security.chat.multiplatform.features.push.domain.chatNotificationKey
import com.security.chat.multiplatform.features.push.domain.entity.NotificationInfo
import com.security.chat.multiplatform.features.user.data.storage.UserStorage
import com.security.chat.multiplatform.features.users.data.storage.UsersStorage
import org.jetbrains.compose.resources.getString
import org.koin.core.module.Module
import securitychat.common.localization.generated.resources.push_channel_name_new_message
import securitychat.common.localization.generated.resources.push_stub_image

public class LocalChatNotifications internal constructor(
    private val chats: ChatsDataHelper,
    private val users: UsersStorage,
    private val userStorage: UserStorage,
    private val chatStorage: ChatStorage,
    private val pushStorage: PushStorage,
    private val presenter: LocalChatNotificationPresenter,
) {

    public suspend fun notifyIncomingMessage(chatId: String, sourceMessageId: String?) {
        val key = chatNotificationKey(chatId, sourceMessageId)
        if (!pushStorage.isNotificationForChatMustBeShown(key)) return
        val user = userStorage.getUserId() ?: return
        val chat = chats.getChatInfo(chatId) ?: return
        if (chat.isReadOnly) return
        val title = (listOf(chat.authorId) + chat.participantIds)
            .distinct().filterNot { it == user }.mapNotNull { users.getUser(it)?.name }
            .joinToString(", ").ifBlank { getString(StringRes.push_channel_name_new_message) }
        val unread = chatStorage.getUnreadMessages(
            chatId = chatId,
            userId = user,
            sourceMessageId = sourceMessageId,
        )
        if (unread.isEmpty()) return
        val messages = unread.map {
            when (it) {
                is MessageSM.Text -> it.text
                is MessageSM.Image -> getString(StringRes.push_stub_image)
            }
        }
        if (pushStorage.isNotificationForChatMustBeShown(key)) {
            presenter.show(
                chatId = chatId,
                info = NotificationInfo(title = title, messages = messages),
                sourceMessageId = sourceMessageId,
            )
        }
    }
}

internal expect class LocalChatNotificationPresenter {
    suspend fun show(chatId: String, info: NotificationInfo, sourceMessageId: String?)
}

internal expect fun Module.registerLocalChatNotificationPresenter()

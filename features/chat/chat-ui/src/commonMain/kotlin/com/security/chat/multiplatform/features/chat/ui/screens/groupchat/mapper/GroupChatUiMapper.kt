package com.security.chat.multiplatform.features.chat.ui.screens.groupchat.mapper

import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.entity.resPrintableText
import com.security.chat.multiplatform.features.chat.domain.entity.ChatInfo
import com.security.chat.multiplatform.features.chat.domain.entity.MessageQuote
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.ChatInfoUM
import securitychat.common.localization.generated.resources.chat_online_members_template
import securitychat.common.localization.generated.resources.group_chat_read_only

internal fun ChatInfo.toUi(): ChatInfoUM {
    if (isReadOnly) {
        return ChatInfoUM(
            text = resPrintableText(StringRes.group_chat_read_only),
            isReadOnly = true,
        )
    }
    return ChatInfoUM(
        text = resPrintableText(
            StringRes.chat_online_members_template,
            this.onlineCount,
            this.totalMembersCount,
        ),
        isReadOnly = false,
    )
}

internal fun MessageUM.toReplyQuote(): MessageQuote? {
    return when (this) {
        is MessageUM.Incoming.Text, is MessageUM.Outgoing.Text ->
            MessageQuote.Text(messageId = id, text = text)

        is MessageUM.Incoming.Image -> MessageQuote.Image(messageId = id, filePath = filePath)
        is MessageUM.Outgoing.Image -> MessageQuote.Image(messageId = id, filePath = filePath)
        is MessageUM.Nothing -> null
    }
}

package com.security.chat.multiplatform.features.chat.component

import com.arkivanov.essenty.lifecycle.subscribe
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.chat.domain.MessageFeedModel
import com.security.chat.multiplatform.features.push.domain.PushModel

internal fun BaseComponentImpl.bindMessageFeed(
    model: MessageFeedModel,
    notificationKey: String,
    onCreate: () -> Unit,
) {
    val pushModel = getDiScope().get<PushModel>()
    lifecycle.subscribe(
        onCreate = onCreate,
        onResume = {
            pushModel.setShowNotificationsForChat(chatId = notificationKey, show = false)
            pushModel.clearNotificationsForChat(notificationKey)
        },
        onPause = {
            model.flushDraft()
            pushModel.setShowNotificationsForChat(chatId = notificationKey, show = true)
        },
    )
}

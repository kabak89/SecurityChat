package com.security.chat.multiplatform.features.chats.domain

import com.security.chat.multiplatform.common.settings.PublicSettings
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

public interface ChatListDisplayManager {

    public val firstAppLaunchFlow: Flow<Unit>
    public val notFirstAppLaunchFlow: Flow<Unit>

    public fun onChatListShown()
}

internal class ChatListDisplayManagerImpl(
    private val publicSettings: PublicSettings,
) : ChatListDisplayManager {

    private val firstLaunchEvents = Channel<Unit>(capacity = Channel.UNLIMITED)
    private val notFirstLaunchEvents = Channel<Unit>(capacity = Channel.UNLIMITED)
    override val firstAppLaunchFlow: Flow<Unit> = firstLaunchEvents.receiveAsFlow()
    override val notFirstAppLaunchFlow: Flow<Unit> = notFirstLaunchEvents.receiveAsFlow()

    override fun onChatListShown() {
        val isFirstAppLaunch = publicSettings.getBoolean(KEY_CHAT_LIST_LAUNCH_RECORDED) != true
        val events = if (isFirstAppLaunch) firstLaunchEvents else notFirstLaunchEvents
        events.trySend(Unit)
        publicSettings.putBoolean(
            key = KEY_CHAT_LIST_LAUNCH_RECORDED,
            value = true,
        )
    }
}

private const val KEY_CHAT_LIST_LAUNCH_RECORDED = "KEY_CHAT_LIST_LAUNCH_RECORDED"

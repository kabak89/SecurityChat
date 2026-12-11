package com.security.chat.multiplatform.features.chats.ui.screens.chatlist

internal sealed interface ChatListEvent {

    data object RequestBluetoothPermission : ChatListEvent
}

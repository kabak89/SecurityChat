package com.security.chat.multiplatform.features.main.component.api

import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanels
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.value.Value
import com.arkivanov.essenty.backhandler.BackHandlerOwner
import com.security.chat.multiplatform.common.core.component.DiScopeHolder
import com.security.chat.multiplatform.features.add_chat.component.api.AddChatComponent
import com.security.chat.multiplatform.features.chat.component.api.ChatComponent
import com.security.chat.multiplatform.features.chat_info.component.api.ChatInfoComponent
import com.security.chat.multiplatform.features.chats.component.api.ChatsComponent
import com.security.chat.multiplatform.features.settings.component.api.SettingsComponent

@OptIn(ExperimentalDecomposeApi::class)
public interface MainComponent : BackHandlerOwner, DiScopeHolder {

    public val panels: Value<ChildPanels<*, ChatsComponent, *, Details, Nothing, Nothing>>

    public fun onBackClicked()
    public fun openGroupChat(chatId: String, sourceMessageId: String? = null)
    public fun handleSendText(text: String)
    public fun setPanelMode(mode: ChildPanelsMode)

    public interface Details : BackHandlerOwner, DiScopeHolder {
        public val childStack: Value<ChildStack<*, Child>>
    }

    public sealed interface Child {
        public val chatId: String?
            get() {
                return when (this) {
                    is Chat -> component.params.value
                    is ChatInfo -> component.chatId
                    is AddChat, is Settings -> null
                }
            }

        public class Chat(public val component: ChatComponent) : Child
        public class ChatInfo(public val component: ChatInfoComponent) : Child
        public class Settings(public val component: SettingsComponent) : Child
        public class AddChat(public val component: AddChatComponent) : Child
    }

    public sealed interface Params {
        public data class GroupChat(val chatId: String, val sourceMessageId: String?) : Params
        public data class ShareText(val text: String) : Params
    }
}

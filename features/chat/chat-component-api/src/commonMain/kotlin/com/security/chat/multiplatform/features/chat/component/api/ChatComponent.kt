package com.security.chat.multiplatform.features.chat.component.api

import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.value.Value
import com.arkivanov.essenty.backhandler.BackHandlerOwner
import com.security.chat.multiplatform.common.core.component.BaseComponent
import com.security.chat.multiplatform.common.core.component.DiScopeHolder
import com.security.chat.multiplatform.features.call.component.api.CallComponent

public interface ChatComponent : BaseComponent, DiScopeHolder, BackHandlerOwner {

    public val params: Params

    public fun onBackClicked()
    public fun openComments(sourceMessageId: String)

    public val childStack: Value<ChildStack<*, Child>>

    public sealed interface Child {
        public class GroupChat(public val component: GroupChatComponent) : Child
        public class Comments(public val component: CommentsComponent) : Child
        public class Call(public val component: CallComponent) : Child
    }

    public data class Params(
        val value: String,
        val initialText: String?,
        val initialSourceMessageId: String?,
    )
}

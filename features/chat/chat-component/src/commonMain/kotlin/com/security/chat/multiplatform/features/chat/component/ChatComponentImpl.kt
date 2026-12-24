package com.security.chat.multiplatform.features.chat.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.navigate
import com.arkivanov.decompose.router.stack.pop
import com.arkivanov.decompose.router.stack.pushNew
import com.arkivanov.decompose.value.Value
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.call.component.CallComponentImpl
import com.security.chat.multiplatform.features.chat.component.api.ChatComponent
import kotlinx.serialization.Serializable
import org.koin.core.scope.Scope

public class ChatComponentImpl(
    override val params: ChatComponent.Params,
    private val onExit: () -> Unit,
    private val onMore: (chatId: String) -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : ChatComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_CHAT,
    ) {

    private val navigation = StackNavigation<Params>()

    override val childStack: Value<ChildStack<*, ChatComponent.Child>> =
        childStack(
            source = navigation,
            serializer = Params.serializer(),
            initialStack = {
                buildList {
                    add(Params.GroupChatParams(chatId = params.value))
                    params.initialSourceMessageId?.let { sourceMessageId ->
                        add(Params.CommentsParams(params.value, sourceMessageId))
                    }
                }
            },
            handleBackButton = true,
            childFactory = ::createChild,
        )

    override fun onBackClicked() {
        navigation.pop()
    }

    override fun openComments(sourceMessageId: String) {
        navigation.navigate { stack ->
            stack.take(1) + Params.CommentsParams(params.value, sourceMessageId)
        }
    }

    private fun createChild(
        params: Params,
        componentContext: ComponentContext,
    ): ChatComponent.Child {
        return when (params) {
            is Params.GroupChatParams -> {
                ChatComponent.Child.GroupChat(
                    component = GroupChatComponentImpl(
                        parentScope = getDiScope(),
                        componentContext = componentContext,
                        onExit = onExit,
                        chatId = params.chatId,
                        initialText = this.params.initialText,
                        onComments = ::openComments,
                        onMore = {
                            onMore(params.chatId)
                        },
                        onCall = {
                            navigation.pushNew(Params.CallParams(chatId = params.chatId))
                        },
                    ),
                )
            }

            is Params.CommentsParams -> {
                ChatComponent.Child.Comments(
                    component = CommentsComponentImpl(
                        chatId = params.chatId,
                        sourceMessageId = params.sourceMessageId,
                        onExit = { navigation.pop() },
                        parentScope = getDiScope(),
                        componentContext = componentContext,
                    ),
                )
            }

            is Params.CallParams -> {
                ChatComponent.Child.Call(
                    component = CallComponentImpl(
                        parentScope = getDiScope(),
                        chatId = params.chatId,
                        onBack = { navigation.pop() },
                        componentContext = componentContext,
                    ),
                )
            }
        }
    }

    @Serializable
    private sealed class Params {

        @Serializable
        data class GroupChatParams(
            val chatId: String,
        ) : Params()

        @Serializable
        data class CommentsParams(val chatId: String, val sourceMessageId: String) : Params()

        @Serializable
        data class CallParams(val chatId: String) : Params()
    }
}

public const val SCOPE_ID_CHAT: String = "SCOPE_ID_CHAT"

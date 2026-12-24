package com.security.chat.multiplatform.features.main.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.router.panels.ChildPanels
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import com.arkivanov.decompose.router.panels.Panels
import com.arkivanov.decompose.router.panels.PanelsNavigation
import com.arkivanov.decompose.router.panels.activateDetails
import com.arkivanov.decompose.router.panels.childPanels
import com.arkivanov.decompose.router.panels.dismissDetails
import com.arkivanov.decompose.router.panels.setMode
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.bringToFront
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.navigate
import com.arkivanov.decompose.router.stack.pop
import com.arkivanov.decompose.router.stack.pushNew
import com.arkivanov.decompose.value.Value
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.add_chat.component.AddChatComponentImpl
import com.security.chat.multiplatform.features.chat.component.ChatComponentImpl
import com.security.chat.multiplatform.features.chat.component.api.ChatComponent
import com.security.chat.multiplatform.features.chat_info.component.ChatInfoComponentImpl
import com.security.chat.multiplatform.features.chats.component.ChatsComponentImpl
import com.security.chat.multiplatform.features.chats.component.api.ChatsComponent
import com.security.chat.multiplatform.features.chats.domain.ChatSelectionManager
import com.security.chat.multiplatform.features.main.component.api.MainComponent
import com.security.chat.multiplatform.features.main.component.api.MainComponent.Child.Chat
import com.security.chat.multiplatform.features.main.component.api.MainComponent.Details
import com.security.chat.multiplatform.features.settings.component.SettingsComponentImpl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import org.koin.core.module.dsl.scopedOf
import org.koin.core.scope.Scope
import org.koin.dsl.bind
import kotlin.uuid.Uuid

@OptIn(ExperimentalDecomposeApi::class, ExperimentalSerializationApi::class)
public class MainComponentImpl(
    params: MainComponent.Params? = null,
    parentScope: Scope,
    componentContext: ComponentContext,
) : MainComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_MAIN,
        scopeDefinitions = {
            scopedOf(::StackChatSelectionManager) bind ChatSelectionManager::class
        },
    ) {

    private val panelNavigation = PanelsNavigation<Unit, Params, Nothing>()
    private val navigation = StackNavigation<Params>()
    private var pendingSharedText = (params as? MainComponent.Params.ShareText)?.text
    private val sharedTextByEntry = mutableMapOf<String, String>()

    override val panels: Value<ChildPanels<*, ChatsComponent, *, Details, Nothing, Nothing>> =
        childPanels(
            source = panelNavigation,
            serializers = Unit.serializer() to Params.serializer(),
            initialPanels = {
                val chat = params as? MainComponent.Params.GroupChat
                Panels(
                    main = Unit,
                    details = chat?.let { Params.GroupChatParams(it.chatId, it.sourceMessageId) },
                )
            },
            handleBackButton = true,
            mainFactory = { _, context ->
                ChatsComponentImpl(
                    componentContext = context,
                    parentScope = getDiScope(),
                    onGroupChatClicked = ::onChatSelected,
                    onSettingsClicked = { openFullScreen(Params.SettingsParams) },
                    onAddChatClicked = { openFullScreen(Params.AddChatParams) },
                )
            },
            detailsFactory = { initial, context ->
                DetailsImpl(
                    initial = initial,
                    parentScope = getDiScope(),
                    componentContext = context,
                )
            },
        )

    private val stack: ChildStack<*, MainComponent.Child>?
        get() = panels.value.details?.instance?.childStack?.value

    override fun onBackClicked() {
        if (stack?.backStack.isNullOrEmpty()) {
            panelNavigation.dismissDetails()
        } else {
            navigation.pop()
        }
    }

    override fun handleSendText(text: String) {
        pendingSharedText = text
        panelNavigation.dismissDetails()
    }

    override fun openGroupChat(chatId: String, sourceMessageId: String?) {
        val chat = (stack?.active?.instance as? Chat)?.component
        val screen = chat?.childStack?.value?.active?.instance
        if (screen is ChatComponent.Child.GroupChat && screen.component.chatId == chatId) {
            if (sourceMessageId != null) screen.component.onCommentsClicked(sourceMessageId)
            return
        }
        if (screen is ChatComponent.Child.Comments && screen.component.chatId == chatId) {
            if (sourceMessageId == screen.component.sourceMessageId) return
            if (sourceMessageId == null) {
                chat.onBackClicked()
            } else {
                chat.openComments(sourceMessageId)
            }
            return
        }
        if (screen is ChatComponent.Child.Call && chat.params.value != chatId) {
            chat.onBackClicked()
        }

        val target = Params.GroupChatParams(chatId, sourceMessageId)
        if (stack == null) {
            panelNavigation.activateDetails(target)
        } else {
            navigation.pushNew(target)
        }
    }

    override fun setPanelMode(mode: ChildPanelsMode) {
        panelNavigation.setMode(mode)
    }

    private fun onChatSelected(chatId: String) {
        val text = pendingSharedText
        pendingSharedText = null
        val target = Params.GroupChatParams(chatId, null)
        if (text != null) sharedTextByEntry[target.entryId] = text
        if (stack == null) {
            panelNavigation.activateDetails(target)
            return
        }

        navigation.navigate { history ->
            val conversations = history.dropLastWhile {
                it is Params.ChatInfoParams || it is Params.AddChatParams
            }
            val current = conversations.lastOrNull() as? Params.GroupChatParams
            if (current?.chatId == chatId && text == null) return@navigate conversations

            val previous = if (current == null) conversations else conversations.dropLast(1)
            val previousChat = previous.lastOrNull() as? Params.GroupChatParams
            if (previousChat?.chatId == chatId && text == null) {
                previous
            } else {
                previous + target
            }
        }
    }

    private fun openFullScreen(params: Params) {
        if (stack == null) {
            panelNavigation.activateDetails(params)
        } else {
            navigation.bringToFront(params)
        }
    }

    private inner class DetailsImpl(
        initial: Params,
        parentScope: Scope,
        componentContext: ComponentContext,
    ) : Details,
        BaseComponentImpl(
            componentContext = componentContext,
            parentScope = parentScope,
            scopeId = SCOPE_ID_MAIN_DETAILS,
        ) {

        override val childStack = childStack(
            source = navigation,
            serializer = Params.serializer(),
            initialConfiguration = initial,
            handleBackButton = true,
            childFactory = ::createChild,
        )

        init {
            val selection = getDiScope().get<StackChatSelectionManager>()
            val subscription = childStack.subscribe { stack ->
                selection.update(stack.active.instance.chatId)
            }
            lifecycle.doOnDestroy {
                subscription.cancel()
                selection.update(null)
            }
        }

        private fun createChild(
            params: Params,
            componentContext: ComponentContext,
        ): MainComponent.Child {
            return when (params) {
                is Params.GroupChatParams -> {
                    Chat(
                        component = ChatComponentImpl(
                            parentScope = getDiScope(),
                            componentContext = componentContext,
                            onExit = ::onBackClicked,
                            onMore = { chatId ->
                                navigation.pushNew(
                                    Params.ChatInfoParams(
                                        chatId = chatId,
                                        entryId = params.entryId,
                                    ),
                                )
                            },
                            params = ChatComponent.Params(
                                value = params.chatId,
                                initialText = sharedTextByEntry.remove(params.entryId),
                                initialSourceMessageId = params.sourceMessageId,
                            ),
                        ),
                    )
                }

                is Params.ChatInfoParams -> {
                    MainComponent.Child.ChatInfo(
                        component = ChatInfoComponentImpl(
                            chatId = params.chatId,
                            onBack = ::onBackClicked,
                            parentScope = getDiScope(),
                            componentContext = componentContext,
                        ),
                    )
                }

                Params.SettingsParams -> {
                    MainComponent.Child.Settings(
                        component = SettingsComponentImpl(
                            parentScope = getDiScope(),
                            componentContext = componentContext,
                            onExit = ::onBackClicked,
                        ),
                    )
                }

                Params.AddChatParams -> {
                    MainComponent.Child.AddChat(
                        component = AddChatComponentImpl(
                            parentScope = getDiScope(),
                            componentContext = componentContext,
                            onBack = ::onBackClicked,
                            onGroupChatCreate = ::onChatSelected,
                        ),
                    )
                }
            }
        }
    }

    private class StackChatSelectionManager : ChatSelectionManager {
        private val selection = MutableStateFlow<String?>(null)
        override val selectedChatId = selection.asStateFlow()

        fun update(chatId: String?) {
            selection.value = chatId
        }
    }

    @Serializable
    private sealed interface Params {

        @Serializable
        data object SettingsParams : Params

        @Serializable
        data object AddChatParams : Params

        @Serializable
        data class GroupChatParams(
            val chatId: String,
            val sourceMessageId: String?,
            val entryId: String = Uuid.random().toString(),
        ) : Params

        @Serializable
        data class ChatInfoParams(
            val chatId: String,
            val entryId: String = Uuid.random().toString(),
        ) : Params
    }
}

private const val SCOPE_ID_MAIN: String = "SCOPE_ID_MAIN"
private const val SCOPE_ID_MAIN_DETAILS: String = "SCOPE_ID_MAIN_DETAILS"

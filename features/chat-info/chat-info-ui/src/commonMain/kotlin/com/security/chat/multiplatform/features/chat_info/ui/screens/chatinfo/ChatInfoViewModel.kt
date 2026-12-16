package com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo

import androidx.lifecycle.viewModelScope
import com.security.chat.multiplatform.common.core.domain.asLceState
import com.security.chat.multiplatform.common.core.domain.startOnSubscribe
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.core.ui.BaseViewModel
import com.security.chat.multiplatform.common.core.ui.entity.UiLceState
import com.security.chat.multiplatform.common.core.ui.entity.isLoading
import com.security.chat.multiplatform.common.core.ui.entity.resPrintableText
import com.security.chat.multiplatform.common.core.ui.mappers.toUiLceState
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogContent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogDescriptor
import com.security.chat.multiplatform.features.chat_info.component.api.ChatInfoMainComponent
import com.security.chat.multiplatform.features.chat_info.domain.ChatInfoModel
import com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo.entity.ChatInfoUM
import com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo.entity.ChatMemberUM
import com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo.mapper.memberRemovalErrorMapper
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import securitychat.common.localization.generated.resources.chat_info_remove
import securitychat.common.localization.generated.resources.chat_info_remove_confirmation
import securitychat.common.localization.generated.resources.chat_info_remove_title
import securitychat.common.localization.generated.resources.common_cancel
import securitychat.common.localization.generated.resources.common_close
import securitychat.common.localization.generated.resources.common_retry

internal class ChatInfoViewModel(
    private val component: ChatInfoMainComponent,
    private val chatInfoModel: ChatInfoModel,
    private val dispatcherProviderInterface: DispatcherProviderInterface,
) : BaseViewModel<ChatInfoState, Unit>() {

    override fun createInitialState(): ChatInfoState {
        return ChatInfoState(
            alertDialogDescriptor = null,
            chatInfoIsLoading = false,
            chatInfo = null,
            removingMemberId = null,
        )
    }

    override fun onPostStart() {
        super.onPostStart()

        chatInfoModel.setChatId(id = component.chatId)

        chatInfoModel.fetchInfo.jobFlow.asLceState().map { it.toUiLceState() }
            .onEach { loadingState ->
                when (loadingState) {
                    is UiLceState.Error -> {
                        val content = AlertDialogContent(
                            title = loadingState.error.title,
                            message = loadingState.error.description,
                            positiveButtonText = resPrintableText(StringRes.common_close),
                            negativeButtonText = resPrintableText(StringRes.common_retry),
                        )
                        val alertDialogDescriptor = AlertDialogDescriptor(
                            content = content,
                            dismissAction = {
                                updateState { it.copy(alertDialogDescriptor = null) }
                            },
                            positiveAction = {
                                updateState { it.copy(alertDialogDescriptor = null) }
                            },
                            negativeAction = {
                                updateState { it.copy(alertDialogDescriptor = null) }
                                chatInfoModel.fetchInfo.startOnSubscribe()
                            },
                        )
                        updateState { it.copy(alertDialogDescriptor = alertDialogDescriptor) }
                    }

                    is UiLceState.Loading,
                    is UiLceState.NotStarted,
                    is UiLceState.Ready,
                        -> Unit
                }

                updateState { it.copy(chatInfoIsLoading = loadingState.isLoading) }
            }
            .flowOn(dispatcherProviderInterface.Default)
            .launchIn(viewModelScope)

        chatInfoModel.getChatInfoFlow()
            .filterNotNull()
            .onEach { info ->
                val chatInfo = ChatInfoUM(
                    canManageMembers = info.canManageMembers,
                    members = info.members.map { member ->
                        ChatMemberUM(
                            id = member.id,
                            username = member.username,
                            isAuthor = member.id == info.authorId,
                        )
                    },
                    isReadOnly = info.isReadOnly,
                )
                updateState { it.copy(chatInfo = chatInfo) }
            }
            .flowOn(dispatcherProviderInterface.Default)
            .launchIn(viewModelScope)

        chatInfoModel.removeMember.jobFlow.asLceState()
            .map { it.toUiLceState(::memberRemovalErrorMapper) }
            .onEach { result ->
                when (result) {
                    is UiLceState.Error -> {
                        val id = currentViewState.removingMemberId ?: return@onEach
                        val descriptor = AlertDialogDescriptor(
                            content = AlertDialogContent(
                                title = result.error.title,
                                message = result.error.description,
                                positiveButtonText = resPrintableText(StringRes.common_retry),
                                negativeButtonText = resPrintableText(StringRes.common_cancel),
                            ),
                            dismissAction = ::dismissDialog,
                            positiveAction = { removeMember(id) },
                            negativeAction = ::dismissDialog,
                        )
                        updateState {
                            it.copy(
                                removingMemberId = null,
                                alertDialogDescriptor = descriptor,
                            )
                        }
                    }

                    UiLceState.Ready -> updateState { it.copy(removingMemberId = null) }
                    UiLceState.Loading, UiLceState.NotStarted -> Unit
                }
            }
            .launchIn(viewModelScope)

        chatInfoModel.fetchInfo.startOnSubscribe()
    }

    fun onRemoveClicked(member: ChatMemberUM) {
        if (member.isAuthor || currentViewState.chatInfo?.canManageMembers != true) return
        if (currentViewState.removingMemberId != null) return
        val descriptor = AlertDialogDescriptor(
            content = removeMemberDialogContent(member.username),
            dismissAction = ::dismissDialog,
            positiveAction = { removeMember(member.id) },
            negativeAction = ::dismissDialog,
        )
        updateState { it.copy(alertDialogDescriptor = descriptor) }
    }

    private fun removeMember(id: String) {
        if (currentViewState.removingMemberId != null) return
        updateState { it.copy(alertDialogDescriptor = null, removingMemberId = id) }
        chatInfoModel.removeMember.startOnSubscribe(id)
    }

    private fun dismissDialog() {
        updateState { it.copy(alertDialogDescriptor = null) }
    }
}

internal fun removeMemberDialogContent(username: String): AlertDialogContent {
    return AlertDialogContent(
        title = resPrintableText(StringRes.chat_info_remove_title, username),
        message = resPrintableText(StringRes.chat_info_remove_confirmation),
        positiveButtonText = resPrintableText(StringRes.chat_info_remove),
        negativeButtonText = resPrintableText(StringRes.common_cancel),
    )
}

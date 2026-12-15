package com.security.chat.multiplatform.features.chats.ui.screens.chatlist

import androidx.lifecycle.viewModelScope
import com.security.chat.multiplatform.common.core.domain.asLceState
import com.security.chat.multiplatform.common.core.domain.startOnSubscribe
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.BaseViewModel
import com.security.chat.multiplatform.common.core.ui.entity.UiLceState
import com.security.chat.multiplatform.common.core.ui.entity.resPrintableText
import com.security.chat.multiplatform.common.core.ui.mappers.toUiLceState
import com.security.chat.multiplatform.common.permission.PermissionsManager
import com.security.chat.multiplatform.common.permission.bluetoothScanRequiresLocation
import com.security.chat.multiplatform.common.permission.entity.AllowanceResult
import com.security.chat.multiplatform.common.permission.entity.Permission
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogContent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogDescriptor
import com.security.chat.multiplatform.features.chats.domain.ChatListDisplayManager
import com.security.chat.multiplatform.features.chats.domain.ChatSelectionManager
import com.security.chat.multiplatform.features.chats.domain.ChatsModel
import com.security.chat.multiplatform.features.chats.ui.screens.chatlist.entity.Chats
import com.security.chat.multiplatform.features.chats.ui.screens.chatlist.mapper.toUi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import securitychat.common.localization.generated.resources.common_allow
import securitychat.common.localization.generated.resources.common_cancel
import securitychat.common.localization.generated.resources.common_close
import securitychat.common.localization.generated.resources.common_retry
import securitychat.common.localization.generated.resources.notification_permission_bluetooth_description
import securitychat.common.localization.generated.resources.notification_permission_bluetooth_location_description
import securitychat.common.localization.generated.resources.notifications_bluetooth_location_restricted_message
import securitychat.common.localization.generated.resources.notifications_bluetooth_location_restricted_title
import securitychat.common.localization.generated.resources.notifications_bluetooth_restricted_message
import securitychat.common.localization.generated.resources.notifications_bluetooth_restricted_title
import securitychat.common.localization.generated.resources.notifications_bluetooth_title
import securitychat.common.localization.generated.resources.permissions_open_settings

internal class ChatListViewModel(
    private val chatsModel: ChatsModel,
    private val chatListDisplayManager: ChatListDisplayManager,
    private val chatSelectionManager: ChatSelectionManager,
    private val permissionsManager: PermissionsManager,
) : BaseViewModel<ChatListState, ChatListEvent>() {

    override fun onPostStart() {
        super.onPostStart()

        chatsModel.fetchChatsList.jobFlow
            .asLceState()
            .map { it.toUiLceState() }
            .onEach { state ->
                val errorDialogContent = when (state) {
                    is UiLceState.Loading,
                    is UiLceState.NotStarted,
                    is UiLceState.Ready,
                        -> null

                    is UiLceState.Error -> AlertDialogContent(
                        title = state.error.title,
                        message = state.error.description,
                        positiveButtonText = resPrintableText(StringRes.common_retry),
                        negativeButtonText = resPrintableText(StringRes.common_close),
                    )
                }
                updateState {
                    it.copy(
                        loadingState = state,
                        errorDialogContent = errorDialogContent,
                    )
                }
            }
            .launchIn(viewModelScope)

        chatsModel.getChatListFlow()
            .onEach { chats ->
                val newChatItems = chats
                    .map { chat ->
                        chat.toUi()
                    }

                val oldChats = currentViewState.chats
                val newChats = oldChats.copy(items = newChatItems)

                updateState { it.copy(chats = newChats) }
            }
            .launchIn(viewModelScope)

        chatSelectionManager.selectedChatId
            .onEach { chatId -> updateState { it.copy(selectedChatId = chatId) } }
            .launchIn(viewModelScope)

        chatsModel.isConnectedToInternetFlow()
            .onEach { isConnectedToInternet ->
                updateState { it.copy(isConnectedToInternet = isConnectedToInternet) }
            }
            .launchIn(viewModelScope)

        chatListDisplayManager.firstAppLaunchFlow
            .launchIn(viewModelScope)

        chatListDisplayManager.notFirstAppLaunchFlow
            .onEach {
                if (permissionsManager.checkPermission(Permission.Bluetooth) == AllowanceResult.Restricted) {
                    showBluetoothPermissionRationale()
                }
            }
            .launchIn(viewModelScope)

        chatsModel.fetchChatsList.startOnSubscribe()
    }

    override fun createInitialState(): ChatListState {
        return ChatListState(
            loadingState = UiLceState.NotStarted,
            chats = Chats.EMPTY,
            selectedChatId = chatSelectionManager.selectedChatId.value,
            errorDialogContent = null,
            bluetoothPermissionDialogDescriptor = null,
            isConnectedToInternet = true,
        )
    }

    fun onRefreshChatsTriggered() {
        chatsModel.fetchChatsList.startOnSubscribe()
    }

    fun onCloseErrorDialogClicked() {
        updateState { it.copy(errorDialogContent = null) }
    }

    fun onReloadChatsClicked() {
        chatsModel.fetchChatsList.startOnSubscribe()
    }

    fun onBluetoothPermissionRequestConfirmed() {
        updateState { it.copy(bluetoothPermissionDialogDescriptor = null) }
        sendEvent(ChatListEvent.RequestBluetoothPermission)
    }

    fun onBluetoothPermissionResult(allowance: AllowanceResult) {
        if (allowance == AllowanceResult.Restricted) {
            showBluetoothPermissionRestrictedDialog()
        } else {
            updateState { it.copy(bluetoothPermissionDialogDescriptor = null) }
        }
    }

    fun onBluetoothPermissionDeclined() {
        showBluetoothPermissionRestrictedDialog()
    }

    fun onOpenBluetoothSettingsClicked() {
        updateState { it.copy(bluetoothPermissionDialogDescriptor = null) }
        permissionsManager.openAppSettings()
    }

    override fun onViewActive() {
        super.onViewActive()
        chatListDisplayManager.onChatListShown()
    }

    private fun showBluetoothPermissionRationale() {
        val locationRequired = bluetoothScanRequiresLocation()
        val descriptor = AlertDialogDescriptor(
            content = AlertDialogContent(
                title = resPrintableText(StringRes.notifications_bluetooth_title),
                message = resPrintableText(
                    if (locationRequired) {
                        StringRes.notification_permission_bluetooth_location_description
                    } else {
                        StringRes.notification_permission_bluetooth_description
                    },
                ),
                positiveButtonText = resPrintableText(StringRes.common_allow),
                negativeButtonText = resPrintableText(StringRes.common_cancel),
            ),
            dismissAction = ::onBluetoothPermissionDeclined,
            positiveAction = ::onBluetoothPermissionRequestConfirmed,
            negativeAction = ::onBluetoothPermissionDeclined,
        )
        updateState { it.copy(bluetoothPermissionDialogDescriptor = descriptor) }
    }

    private fun showBluetoothPermissionRestrictedDialog() {
        val locationRequired = bluetoothScanRequiresLocation()
        val descriptor = AlertDialogDescriptor(
            content = AlertDialogContent(
                title = resPrintableText(
                    if (locationRequired) {
                        StringRes.notifications_bluetooth_location_restricted_title
                    } else {
                        StringRes.notifications_bluetooth_restricted_title
                    },
                ),
                message = resPrintableText(
                    if (locationRequired) {
                        StringRes.notifications_bluetooth_location_restricted_message
                    } else {
                        StringRes.notifications_bluetooth_restricted_message
                    },
                ),
                positiveButtonText = resPrintableText(StringRes.permissions_open_settings),
                negativeButtonText = resPrintableText(StringRes.common_cancel),
            ),
            dismissAction = ::closeBluetoothPermissionDialog,
            positiveAction = ::onOpenBluetoothSettingsClicked,
            negativeAction = ::closeBluetoothPermissionDialog,
        )
        updateState { it.copy(bluetoothPermissionDialogDescriptor = descriptor) }
    }

    private fun closeBluetoothPermissionDialog() {
        updateState { it.copy(bluetoothPermissionDialogDescriptor = null) }
    }
}

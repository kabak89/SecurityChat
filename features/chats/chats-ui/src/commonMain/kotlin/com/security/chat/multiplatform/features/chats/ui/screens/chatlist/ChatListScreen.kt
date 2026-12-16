package com.security.chat.multiplatform.features.chats.ui.screens.chatlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.Screen
import com.security.chat.multiplatform.common.core.ui.SingleEventEffect
import com.security.chat.multiplatform.common.core.ui.entity.UiLceState
import com.security.chat.multiplatform.common.core.ui.entity.isLoading
import com.security.chat.multiplatform.common.icons.kit.DrawableRes
import com.security.chat.multiplatform.common.permission.createLauncher
import com.security.chat.multiplatform.common.permission.entity.AllowanceResult
import com.security.chat.multiplatform.common.permission.entity.Permission
import com.security.chat.multiplatform.common.ui.kit.components.CenterContent
import com.security.chat.multiplatform.common.ui.kit.components.SideContent
import com.security.chat.multiplatform.common.ui.kit.components.ToolbarComponent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogComponent
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import com.security.chat.multiplatform.features.chats.component.api.ChatListComponent
import com.security.chat.multiplatform.features.chats.ui.screens.chatlist.entity.ChatItem
import com.security.chat.multiplatform.features.chats.ui.screens.chatlist.entity.Chats
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.stringResource
import securitychat.common.icons_kit.generated.resources.ic_add
import securitychat.common.icons_kit.generated.resources.ic_settings
import securitychat.common.localization.generated.resources.chat_list_read_only
import securitychat.common.localization.generated.resources.chat_list_title
import securitychat.common.localization.generated.resources.chat_list_title_not_connected

@Composable
public fun ChatListScreen(
    component: ChatListComponent,
) {
    Screen(
        component = component,
        screenName = "ChatListScreen",
    ) { state: ChatListState, vm: ChatListViewModel ->
        ChatListContent(
            modifier = Modifier
                .fillMaxSize(),
            state = state,
            events = vm.viewEvent,
            onAddClicked = component::onAddClicked,
            onSettingsClicked = component::onSettingsClicked,
            onRefreshChatsTriggered = vm::onRefreshChatsTriggered,
            onCloseErrorDialogClicked = vm::onCloseErrorDialogClicked,
            onReloadChatsClicked = vm::onReloadChatsClicked,
            onGroupChatClicked = component::onGroupChatClicked,
            onBluetoothPermissionResult = vm::onBluetoothPermissionResult,
        )
    }
}

@Composable
internal fun ChatListContent(
    modifier: Modifier = Modifier,
    state: ChatListState,
    events: Flow<ChatListEvent>,
    onAddClicked: () -> Unit,
    onSettingsClicked: () -> Unit,
    onRefreshChatsTriggered: () -> Unit,
    onGroupChatClicked: (chatId: String) -> Unit,
    onCloseErrorDialogClicked: () -> Unit,
    onReloadChatsClicked: () -> Unit,
    onBluetoothPermissionResult: (AllowanceResult) -> Unit,
) {
    val permissionLauncher = createLauncher(
        permission = Permission.Bluetooth,
        onResult = onBluetoothPermissionResult,
    )
    SingleEventEffect(
        sideEffectFlow = events,
        collector = { event ->
            when (event) {
                ChatListEvent.RequestBluetoothPermission -> permissionLauncher.request()
            }
        },
    )
    val hazeState = rememberHazeState()
    Column(
        modifier = modifier
            .background(AppTheme.colors.backgroundPrimary)
            .fillMaxSize()
            .systemBarsPadding()
            .hazeSource(hazeState),
    ) {
        val titleStringRes = if (state.isConnectedToInternet) {
            StringRes.chat_list_title
        } else {
            StringRes.chat_list_title_not_connected
        }
        ToolbarComponent(
            modifier = Modifier
                .fillMaxWidth(),
            startContent = SideContent.Button(
                icon = DrawableRes.ic_settings,
                onClicked = onSettingsClicked,
            ),
            centerContent = CenterContent.Title(
                text = stringResource(titleStringRes),
            ),
            endContent = SideContent.Button(
                icon = DrawableRes.ic_add,
                onClicked = onAddClicked,
            ),
        )
        PullToRefreshBox(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            isRefreshing = state.loadingState.isLoading,
            onRefresh = onRefreshChatsTriggered,
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
            ) {
                val lastIndex = state.chats.items.lastIndex

                state.chats.items.forEachIndexed { index, chat ->
                    item(key = chat.id) {
                        ChatComponent(
                            modifier = Modifier.fillMaxWidth(),
                            chat = chat,
                            isSelected = chat.id == state.selectedChatId,
                            onChatClicked = {
                                onGroupChatClicked(chat.id)
                            },
                        )
                        if (index != lastIndex) {
                            Divider(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    val permissionDialogDescriptor = state.bluetoothPermissionDialogDescriptor
    if (permissionDialogDescriptor != null) {
        AlertDialogComponent(
            content = permissionDialogDescriptor.content,
            hazeState = hazeState,
            onDismissRequest = permissionDialogDescriptor.dismissAction,
            onPositiveButtonClicked = permissionDialogDescriptor.positiveAction,
            onNegativeButtonClicked = permissionDialogDescriptor.negativeAction,
        )
    } else if (state.errorDialogContent != null) {
        AlertDialogComponent(
            content = state.errorDialogContent,
            hazeState = hazeState,
            onDismissRequest = onCloseErrorDialogClicked,
            onPositiveButtonClicked = onReloadChatsClicked,
            onNegativeButtonClicked = onCloseErrorDialogClicked,
        )
    }
}

@Composable
private fun Divider(
    modifier: Modifier = Modifier,
) {
    val elementColor = AppTheme.colors.element
    val dividerColor = remember { elementColor.copy(alpha = 0.3f) }
    Spacer(
        modifier = modifier
            .height(1.dp)
            .background(color = dividerColor),
    )
}

@Composable
private fun ChatComponent(
    modifier: Modifier = Modifier,
    chat: ChatItem,
    isSelected: Boolean,
    onChatClicked: (String) -> Unit,
) {
    val background = if (isSelected) {
        AppTheme.colors.accent.copy(alpha = 0.3f)
    } else {
        Color.Transparent
    }
    Row(
        modifier = modifier
            .heightIn(min = 48.dp)
            .background(background)
            .semantics { selected = isSelected }
            .clickable(
                onClick = {
                    onChatClicked.invoke(chat.id)
                },
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    color = AppTheme.colors.element,
                    shape = AppTheme.shapes.circle,
                ),
        ) {
            Text(
                modifier = Modifier
                    .align(alignment = Alignment.Center),
                text = chat.abbreviation,
                color = AppTheme.colors.textSecondary,
                style = AppTheme.typography.title,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            modifier = Modifier.weight(1f),
            text = chat.text,
            color = AppTheme.colors.textPrimary,
            style = AppTheme.typography.title2,
        )
        if (chat.isReadOnly) {
            Text(
                modifier = Modifier.padding(start = 12.dp),
                text = stringResource(StringRes.chat_list_read_only),
                color = AppTheme.colors.textSuppressed,
                style = AppTheme.typography.annotation,
            )
        } else if (chat.unreadCount > 0L) {
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 24.dp)
                    .widthIn(min = 24.dp)
                    .background(
                        color = AppTheme.colors.accent,
                        shape = AppTheme.shapes.circle,
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = chat.unreadCount.toString(),
                    color = AppTheme.colors.contrast,
                    style = AppTheme.typography.annotation,
                )
            }
        }
    }
}

@Preview
@Composable
internal fun ChatListReadOnlyPreview() {
    ChatListContentPreview(readOnly = true)
}

@Preview
@Composable
internal fun ChatListContentPreview(selectedChatId: String? = null, readOnly: Boolean = false) {
    AppTheme {
        ChatListContent(
            modifier = Modifier.fillMaxSize(),
            state = ChatListState(
                selectedChatId = selectedChatId,
                loadingState = UiLceState.Ready,
                chats = Chats(
                    items = listOf(
                        ChatItem(
                            id = "id-1",
                            text = "user_1",
                            abbreviation = "U1",
                            unreadCount = 0L,
                            isReadOnly = readOnly,
                        ),
                        ChatItem(
                            id = "id-2",
                            text = "user_2",
                            abbreviation = "U2",
                            unreadCount = 0L,
                            isReadOnly = false,
                        ),
                    ),
                ),
                errorDialogContent = null,
                bluetoothPermissionDialogDescriptor = null,
                isConnectedToInternet = true,
            ),
            events = emptyFlow(),
            onAddClicked = {},
            onSettingsClicked = {},
            onRefreshChatsTriggered = {},
            onCloseErrorDialogClicked = {},
            onReloadChatsClicked = {},
            onBluetoothPermissionResult = {},
            onGroupChatClicked = {},
        )
    }
}

@Preview
@Composable
internal fun ChatListContentUnreadPreview(useDarkTheme: Boolean = false) {
    AppTheme(useDarkTheme = useDarkTheme) {
        ChatListContent(
            modifier = Modifier.fillMaxSize(),
            state = ChatListState(
                selectedChatId = null,
                loadingState = UiLceState.Ready,
                chats = Chats(
                    items = listOf(
                        ChatItem(
                            id = "id-1",
                            text = "user_1",
                            abbreviation = "U1",
                            unreadCount = 1L,
                            isReadOnly = false,
                        ),
                        ChatItem(
                            id = "id-2",
                            text = "user_2",
                            abbreviation = "U2",
                            unreadCount = 12L,
                            isReadOnly = false,
                        ),
                        ChatItem(
                            id = "id-3",
                            text = "Alice, Bob, Charlie, Diana, Elizabeth, Frank, George, Helen",
                            abbreviation = "AB",
                            unreadCount = 1234L,
                            isReadOnly = false,
                        ),
                        ChatItem(
                            id = "id-4",
                            text = "Alice, Bob, Charlie, Diana, Elizabeth, Frank, George, Helen",
                            abbreviation = "AB",
                            unreadCount = 0L,
                            isReadOnly = false,
                        ),
                    ),
                ),
                errorDialogContent = null,
                bluetoothPermissionDialogDescriptor = null,
                isConnectedToInternet = true,
            ),
            events = emptyFlow(),
            onAddClicked = {},
            onSettingsClicked = {},
            onRefreshChatsTriggered = {},
            onCloseErrorDialogClicked = {},
            onReloadChatsClicked = {},
            onBluetoothPermissionResult = {},
            onGroupChatClicked = {},
        )
    }
}

@Preview
@Composable
internal fun ChatListContentLoadingPreview() {
    AppTheme {
        ChatListContent(
            modifier = Modifier.fillMaxSize(),
            state = ChatListState(
                selectedChatId = null,
                loadingState = UiLceState.Loading,
                chats = Chats.EMPTY,
                errorDialogContent = null,
                bluetoothPermissionDialogDescriptor = null,
                isConnectedToInternet = true,
            ),
            events = emptyFlow(),
            onAddClicked = {},
            onSettingsClicked = {},
            onRefreshChatsTriggered = {},
            onCloseErrorDialogClicked = {},
            onReloadChatsClicked = {},
            onBluetoothPermissionResult = {},
            onGroupChatClicked = {},
        )
    }
}

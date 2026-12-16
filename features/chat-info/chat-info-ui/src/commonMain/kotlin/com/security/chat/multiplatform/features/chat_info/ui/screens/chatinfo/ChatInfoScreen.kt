package com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.Screen
import com.security.chat.multiplatform.common.icons.kit.DrawableRes
import com.security.chat.multiplatform.common.ui.kit.components.ButtonContent
import com.security.chat.multiplatform.common.ui.kit.components.ButtonPrimary
import com.security.chat.multiplatform.common.ui.kit.components.CenterContent
import com.security.chat.multiplatform.common.ui.kit.components.SideContent
import com.security.chat.multiplatform.common.ui.kit.components.ToolbarComponent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogComponent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogDescriptor
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import com.security.chat.multiplatform.features.chat_info.component.api.ChatInfoMainComponent
import com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo.entity.ChatInfoUM
import com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo.entity.ChatMemberUM
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import securitychat.common.icons_kit.generated.resources.ic_back
import securitychat.common.icons_kit.generated.resources.ic_remove
import securitychat.common.localization.generated.resources.chat_info_add_members
import securitychat.common.localization.generated.resources.chat_info_author
import securitychat.common.localization.generated.resources.chat_info_remove_action
import securitychat.common.localization.generated.resources.chat_info_removed
import securitychat.common.localization.generated.resources.chat_info_title

@Composable
public fun ChatInfoScreen(
    component: ChatInfoMainComponent,
) {
    Screen(
        component = component,
        screenName = "ChatInfoScreen",
    ) { state: ChatInfoState, vm: ChatInfoViewModel ->
        ChatInfoContent(
            state = state,
            onBackClicked = component::onBackClicked,
            onAddMembersClicked = component::onAddMembersClicked,
            onRemoveClicked = vm::onRemoveClicked,
        )
    }
}

@Preview
@Composable
internal fun ChatInfoScreenPreview() {
    ChatInfoPreview()
}

@Preview
@Composable
internal fun ChatInfoScreenPreviewLoading() {
    ChatInfoPreview(loading = true)
}

@Preview
@Composable
internal fun ChatInfoMemberPreview() {
    ChatInfoPreview(canManage = false)
}

@Preview
@Composable
internal fun ChatInfoConfirmationPreview() {
    ChatInfoPreview(confirm = true)
}

@Preview
@Composable
internal fun ChatInfoRemovingPreview() {
    ChatInfoPreview(removing = true)
}

@Composable
private fun ChatInfoContent(
    state: ChatInfoState,
    onBackClicked: () -> Unit,
    onAddMembersClicked: () -> Unit,
    onRemoveClicked: (ChatMemberUM) -> Unit,
) {
    val hazeState = rememberHazeState()
    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(AppTheme.colors.backgroundPrimary)
                .navigationBarsPadding()
                .hazeSource(hazeState),
        ) {
            ToolbarComponent(
                modifier = Modifier.fillMaxWidth().statusBarsPadding(),
                startContent = SideContent.Button(
                    icon = DrawableRes.ic_back,
                    onClicked = onBackClicked,
                ),
                centerContent = CenterContent.Title(text = stringResource(StringRes.chat_info_title)),
            )
            val info = state.chatInfo
            when {
                state.chatInfoIsLoading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        color = AppTheme.colors.element,
                    )
                }

                info == null -> Unit
                info.isReadOnly -> {
                    Text(
                        text = stringResource(StringRes.chat_info_removed),
                        modifier = Modifier.padding(16.dp),
                        color = AppTheme.colors.textPrimary,
                    )
                }

                else -> {
                    if (info.canManageMembers) {
                        ButtonPrimary(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            onClicked = onAddMembersClicked,
                            enabled = state.removingMemberId == null,
                            content = ButtonContent.Text(text = stringResource(StringRes.chat_info_add_members)),
                        )
                    }
                    LazyColumn(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                        items(items = info.members, key = { it.id }) { member ->
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                                    .padding(start = 16.dp, end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    text = member.username,
                                    color = AppTheme.colors.textPrimary,
                                    style = AppTheme.typography.title2,
                                )
                                if (member.isAuthor) {
                                    Text(
                                        modifier = Modifier.padding(end = 8.dp),
                                        text = stringResource(StringRes.chat_info_author),
                                        color = AppTheme.colors.textSuppressed,
                                        style = AppTheme.typography.annotation,
                                    )
                                } else if (state.removingMemberId == member.id) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.padding(12.dp).size(24.dp),
                                        color = AppTheme.colors.element,
                                    )
                                } else if (info.canManageMembers) {
                                    IconButton(
                                        onClick = { onRemoveClicked(member) },
                                        enabled = state.removingMemberId == null,
                                    ) {
                                        Icon(
                                            painter = painterResource(DrawableRes.ic_remove),
                                            contentDescription = stringResource(
                                                StringRes.chat_info_remove_action,
                                                member.username,
                                            ),
                                            tint = AppTheme.colors.element,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        state.alertDialogDescriptor?.let { dialog ->
            AlertDialogComponent(
                content = dialog.content,
                hazeState = hazeState,
                onDismissRequest = dialog.dismissAction,
                onPositiveButtonClicked = dialog.positiveAction,
                onNegativeButtonClicked = dialog.negativeAction,
            )
        }
    }
}

@Composable
private fun ChatInfoPreview(
    loading: Boolean = false,
    canManage: Boolean = true,
    confirm: Boolean = false,
    removing: Boolean = false,
) {
    val dialog = if (confirm) {
        AlertDialogDescriptor(
            content = removeMemberDialogContent("Sofia"),
            dismissAction = {},
            positiveAction = {},
            negativeAction = {},
        )
    } else {
        null
    }
    AppTheme {
        ChatInfoContent(
            state = ChatInfoState(
                alertDialogDescriptor = dialog,
                chatInfoIsLoading = loading,
                removingMemberId = if (removing) "2" else null,
                chatInfo = ChatInfoUM(
                    canManageMembers = canManage,
                    isReadOnly = false,
                    members = listOf(
                        ChatMemberUM(id = "1", username = "Alex", isAuthor = true),
                        ChatMemberUM(id = "2", username = "Sofia", isAuthor = false),
                        ChatMemberUM(id = "3", username = "Ivan", isAuthor = false),
                    ),
                ),
            ),
            onBackClicked = {},
            onAddMembersClicked = {},
            onRemoveClicked = {},
        )
    }
}

package com.security.chat.multiplatform.features.chat.ui.screens.groupchat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.Screen
import com.security.chat.multiplatform.common.core.ui.entity.UiLceState
import com.security.chat.multiplatform.common.core.ui.entity.rawPrintableText
import com.security.chat.multiplatform.common.core.ui.entity.resolve
import com.security.chat.multiplatform.common.icons.kit.DrawableRes
import com.security.chat.multiplatform.common.ui.kit.components.ButtonContent
import com.security.chat.multiplatform.common.ui.kit.components.CenterContent
import com.security.chat.multiplatform.common.ui.kit.components.SideContent
import com.security.chat.multiplatform.common.ui.kit.components.ToolbarComponent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogComponent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogDescriptor
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import com.security.chat.multiplatform.features.chat.component.api.GroupChatComponent
import com.security.chat.multiplatform.features.chat.domain.entity.PickedImage
import com.security.chat.multiplatform.features.chat.ui.screens.common.MessageFeedLayout
import com.security.chat.multiplatform.features.chat.ui.screens.common.MessageInput
import com.security.chat.multiplatform.features.chat.ui.screens.common.ReadOnlyMessagePanel
import com.security.chat.multiplatform.features.chat.ui.screens.common.component.IncomingMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.common.component.MessageQuoteComponent
import com.security.chat.multiplatform.features.chat.ui.screens.common.component.OutgoingMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageQuoteUM
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageStatusUM
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.CommentLinkComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.FullscreenImageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.IncomingImageMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.MessageActionsComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.OutgoingImageMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.SyncComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.rememberPhotoPickerLauncher
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.ChatInfoUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.CommentSummaryUM
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import securitychat.common.icons_kit.generated.resources.Res
import securitychat.common.icons_kit.generated.resources.ic_back
import securitychat.common.icons_kit.generated.resources.ic_call
import securitychat.common.icons_kit.generated.resources.ic_info
import securitychat.common.icons_kit.generated.resources.ic_remove
import securitychat.common.localization.generated.resources.group_chat_cancel_reply
import kotlin.time.Duration.Companion.seconds

@Composable
internal fun GroupChatScreen(
    component: GroupChatComponent,
    showBackButton: Boolean,
    onFullscreenImageChanged: (Boolean) -> Unit,
) {
    Screen(
        component = component,
        screenName = "GroupChatScreen",
    ) { state: GroupChatState, vm: GroupChatViewModel ->
        val messages = vm.messages.collectAsLazyPagingItems()
        if (state.fullscreenImage != null) {
            DisposableEffect(component) {
                onFullscreenImageChanged(true)
                onDispose { onFullscreenImageChanged(false) }
            }
        }

        GroupChatContent(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            state = state,
            messages = messages,
            onBackClicked = if (showBackButton) component::onExitClicked else null,
            onMessageEdited = vm::onMessageEdited,
            onImagePicked = vm::onImagePicked,
            onSendMessageClicked = vm::onSendMessageClicked,
            onSyncClicked = vm::onSyncClicked,
            onMoreClicked = component::onMoreClicked,
            onCallClicked = component::onCallClicked,
            onImageClicked = vm::onImageClicked,
            onMessageClicked = vm::onMessageClicked,
            onCommentsClicked = component::onCommentsClicked,
            onMessageMenuDismissed = vm::onMessageMenuDismissed,
            onDeleteMessageClicked = vm::onDeleteMessageClicked,
            onReplyClicked = vm::onReplyClicked,
            onCancelReplyClicked = vm::onCancelReplyClicked,
            onLoadMessagesAround = vm::loadMessagesAround,
            onFullscreenImageDismissed = vm::onFullscreenImageDismissed,
            onNewestVisibleMessageChanged = vm::onNewestVisibleMessageChanged,
        )
    }
}

@Preview
@Composable
internal fun GroupChatScreenPreview() {
    GroupChatPreview(showDeleteConfirmation = false)
}

@Preview
@Composable
internal fun GroupChatDeleteConfirmationPreview() {
    GroupChatPreview(showDeleteConfirmation = true)
}

@Preview
@Composable
internal fun GroupChatReplyPreview() {
    GroupChatPreview(showDeleteConfirmation = false, showReply = true)
}

@Preview
@Composable
internal fun GroupChatPanePreview() {
    GroupChatPreview(showDeleteConfirmation = false, onBackClicked = null)
}

@Preview
@Composable
internal fun GroupChatReadOnlyPreview() {
    GroupChatPreview(showDeleteConfirmation = false, readOnly = true)
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun GroupChatContent(
    modifier: Modifier,
    state: GroupChatState,
    messages: LazyPagingItems<MessageUM>,
    onBackClicked: (() -> Unit)?,
    onMessageEdited: (String) -> Unit,
    onImagePicked: (PickedImage) -> Unit,
    onSendMessageClicked: () -> Unit,
    onSyncClicked: () -> Unit,
    onMoreClicked: () -> Unit,
    onCallClicked: () -> Unit,
    onImageClicked: (message: MessageUM) -> Unit,
    onFullscreenImageDismissed: () -> Unit,
    onMessageClicked: (MessageUM) -> Unit = {},
    onCommentsClicked: (String) -> Unit = {},
    onMessageMenuDismissed: () -> Unit = {},
    onDeleteMessageClicked: () -> Unit = {},
    onReplyClicked: (MessageUM) -> Unit = {},
    onCancelReplyClicked: () -> Unit = {},
    onLoadMessagesAround: (String) -> Unit = {},
    onNewestVisibleMessageChanged: (String?) -> Unit = {},
) {
    val photoPickerLauncher = rememberPhotoPickerLauncher(
        onImagePicked = onImagePicked,
    )
    val hazeState = rememberHazeState()
    val fullscreenImage = state.fullscreenImage
    val dismissFullscreenImage by rememberUpdatedState(onFullscreenImageDismissed)
    LaunchedEffect(fullscreenImage?.messageId, messages) {
        val messageId = fullscreenImage?.messageId ?: return@LaunchedEffect
        snapshotFlow {
            messages.loadState.refresh is LoadState.NotLoading &&
                    messages.itemSnapshotList.items.none { it.id == messageId }
        }.collect { deleted ->
            if (deleted) dismissFullscreenImage()
        }
    }
    if (fullscreenImage != null && !LocalInspectionMode.current) {
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = true,
            onBackCompleted = onFullscreenImageDismissed,
        )
    }
    SharedTransitionLayout(
        modifier = modifier
            .background(AppTheme.colors.backgroundPrimary)
            .fillMaxSize(),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
        ) {
            val lazyListState = rememberLazyListState()
            var quoteJumpId by remember { mutableStateOf<String?>(null) }
            val onQuoteClicked = { messageId: String -> quoteJumpId = messageId }

            LaunchedEffect(quoteJumpId, messages) {
                val messageId = quoteJumpId ?: return@LaunchedEffect
                val loadedIndex = messages.itemSnapshotList.items
                    .indexOfFirst { it.id == messageId }
                if (loadedIndex >= 0) {
                    lazyListState.animateScrollToItem(loadedIndex)
                } else {
                    onLoadMessagesAround(messageId)
                    withTimeoutOrNull(5.seconds) {
                        val index = snapshotFlow {
                            messages.itemSnapshotList.items.indexOfFirst { it.id == messageId }
                        }.first { it >= 0 }
                        lazyListState.scrollToItem(index)
                    }
                }
                quoteJumpId = null
            }

            MessageFeedLayout(
                modifier = Modifier.fillMaxSize(),
                messages = messages,
                hazeState = hazeState,
                lazyListState = lazyListState,
                stickToNewest = quoteJumpId == null,
                onNewestVisibleMessageChanged = onNewestVisibleMessageChanged,
                toolbar = { toolbarModifier ->
                    Toolbar(
                        modifier = toolbarModifier,
                        state = state,
                        onBackClicked = onBackClicked,
                        onSyncClicked = onSyncClicked,
                        onMoreClicked = onMoreClicked,
                        onCallClicked = onCallClicked,
                    )
                },
                input = { panelModifier ->
                    if (state.chatInfo.isReadOnly) {
                        ReadOnlyMessagePanel(panelModifier)
                    } else {
                        EditMessageComponent(
                            modifier = panelModifier,
                            message = state.message,
                            replyQuote = state.replyQuote,
                            onQuoteClicked = onQuoteClicked,
                            onCancelReplyClicked = onCancelReplyClicked,
                            onMessageEdited = onMessageEdited,
                            onAttachClicked = photoPickerLauncher::launch,
                            onSendMessageClicked = onSendMessageClicked,
                        )
                    }
                },
            ) { message, showSenderName, animation ->
                val openComments = {
                    onMessageMenuDismissed()
                    onCommentsClicked(message.id)
                }
                Column {
                    MessageActionsComponent(
                        modifier = Modifier
                            .testTag("message_actions_${message.id}")
                            .fillMaxWidth()
                            .then(animation),
                        expanded = state.messageMenuId == message.id,
                        enabled = state.deletingMessageId == null || message is MessageUM.Incoming,
                        onClicked = { onMessageClicked(message) },
                        onDismiss = onMessageMenuDismissed,
                        onCommentClicked = openComments,
                        onReplyClicked = { onReplyClicked(message) },
                        onDeleteClicked = onDeleteMessageClicked.takeIf { message is MessageUM.Outgoing },
                    ) {
                        GroupMessageContent(
                            message = message,
                            showSenderName = showSenderName,
                            onImageClicked = onImageClicked,
                            sharedTransitionScope = this@SharedTransitionLayout,
                            fullscreenMessageId = fullscreenImage?.messageId,
                            onQuoteClicked = onQuoteClicked,
                        )
                    }
                    state.comments[message.id]?.let { summary ->
                        CommentLinkComponent(
                            summary = summary,
                            outgoing = message is MessageUM.Outgoing,
                            onClick = openComments,
                        )
                    }
                }
            }
            AnimatedContent(
                targetState = fullscreenImage,
                modifier = Modifier
                    .fillMaxSize(),
                label = "fullscreenImage",
                transitionSpec = {
                    fadeIn() togetherWith fadeOut()
                },
            ) { image ->
                if (image != null) {
                    FullscreenImageComponent(
                        modifier = Modifier
                            .fillMaxSize()
                            .sharedElement(
                                sharedContentState = rememberSharedContentState(
                                    key = image.messageId,
                                ),
                                animatedVisibilityScope = this@AnimatedContent,
                            )
                            .background(AppTheme.colors.backgroundPrimary),
                        filePath = image.filePath,
                        enableZoom = !this@SharedTransitionLayout.isTransitionActive,
                        onDismiss = onFullscreenImageDismissed,
                    )
                }
            }
            val dialog = state.alertDialogDescriptor ?: state.failedCommentDialog
            if (dialog != null) {
                AlertDialogComponent(
                    content = dialog.content,
                    onDismissRequest = dialog.dismissAction,
                    onPositiveButtonClicked = dialog.positiveAction,
                    onNegativeButtonClicked = dialog.negativeAction,
                    hazeState = hazeState,
                )
            }
        }
    }
}

@Preview
@Composable
internal fun ChatWithCommentsPreview() {
    GroupChatPreview(showDeleteConfirmation = false, withComments = true)
}

@Preview
@Composable
internal fun FailedCommentPreview() {
    GroupChatPreview(showDeleteConfirmation = false, failedComment = "Can we meet tomorrow?")
}

@Composable
private fun Toolbar(
    modifier: Modifier = Modifier,
    state: GroupChatState,
    onBackClicked: (() -> Unit)?,
    onSyncClicked: () -> Unit,
    onMoreClicked: () -> Unit,
    onCallClicked: () -> Unit,
) {
    ToolbarComponent(
        modifier = modifier,
        startContent = onBackClicked?.let {
            SideContent.Button(icon = DrawableRes.ic_back, onClicked = it)
        },
        centerContent = CenterContent.Custom(
            content = {
                ChatInfoComponent(
                    modifier = Modifier
                        .fillMaxHeight()
                        .padding(start = 16.dp),
                    chatInfo = state.chatInfo,
                )
            },
        ),
        endContent = if (state.chatInfo.isReadOnly) {
            null
        } else {
            SideContent.Custom(
                content = {
                    Row {
                        SyncComponent(
                            syncState = state.syncState,
                            onSyncClicked = onSyncClicked,
                        )
                        ButtonContent(
                            icon = DrawableRes.ic_info,
                            onClicked = onMoreClicked,
                        )
                        ButtonContent(
                            icon = DrawableRes.ic_call,
                            onClicked = onCallClicked,
                        )
                    }
                },
            )
        },
    )
}

@Composable
private fun ChatInfoComponent(
    modifier: Modifier = Modifier,
    chatInfo: ChatInfoUM,
) {
    Box(
        modifier = modifier,
    ) {
        Text(
            modifier = Modifier.align(Alignment.Center),
            color = AppTheme.colors.textPrimary,
            style = AppTheme.typography.title,
            text = chatInfo.text.resolve(),
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun GroupMessageContent(
    message: MessageUM,
    showSenderName: Boolean,
    onImageClicked: (MessageUM) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    fullscreenMessageId: String?,
    onQuoteClicked: (String) -> Unit,
) {
    when (message) {
        is MessageUM.Incoming.Text -> IncomingMessageComponent(
            modifier = Modifier.fillMaxWidth(),
            message = message,
            showSenderName = showSenderName,
            onQuoteClicked = onQuoteClicked,
        )

        is MessageUM.Incoming.Image -> IncomingImageMessageComponent(
            modifier = Modifier.fillMaxWidth(),
            message = message,
            showSenderName = showSenderName,
            onClicked = { onImageClicked(message) },
            sharedTransitionScope = sharedTransitionScope,
            isFullscreenVisible = fullscreenMessageId == message.id,
            onQuoteClicked = onQuoteClicked,
        )

        is MessageUM.Outgoing.Text -> OutgoingMessageComponent(
            modifier = Modifier.fillMaxWidth(),
            message = message,
            onQuoteClicked = onQuoteClicked,
        )

        is MessageUM.Outgoing.Image -> OutgoingImageMessageComponent(
            modifier = Modifier.fillMaxWidth(),
            message = message,
            onClicked = { onImageClicked(message) },
            sharedTransitionScope = sharedTransitionScope,
            isFullscreenVisible = fullscreenMessageId == message.id,
            onQuoteClicked = onQuoteClicked,
        )

        is MessageUM.Nothing -> Unit
    }
}

@Composable
private fun EditMessageComponent(
    modifier: Modifier = Modifier,
    message: String,
    replyQuote: MessageQuoteUM?,
    onQuoteClicked: (String) -> Unit,
    onCancelReplyClicked: () -> Unit,
    onMessageEdited: (String) -> Unit,
    onAttachClicked: () -> Unit,
    onSendMessageClicked: () -> Unit,
) {
    Column(modifier = modifier) {
        if (replyQuote != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    MessageQuoteComponent(
                        quote = replyQuote,
                        onClicked = { onQuoteClicked(replyQuote.messageId) },
                    )
                }
                IconButton(onClick = onCancelReplyClicked) {
                    Icon(
                        imageVector = vectorResource(Res.drawable.ic_remove),
                        contentDescription = stringResource(StringRes.group_chat_cancel_reply),
                        tint = AppTheme.colors.element,
                    )
                }
            }
        }
        MessageInput(
            message = message,
            hint = "Message",
            onMessageEdited = onMessageEdited,
            onAttachClicked = onAttachClicked,
            onSendMessageClicked = onSendMessageClicked,
        )
    }
}

@Composable
private fun GroupChatPreview(
    showDeleteConfirmation: Boolean,
    showReply: Boolean = false,
    withComments: Boolean = false,
    failedComment: String? = null,
    readOnly: Boolean = false,
    onBackClicked: (() -> Unit)? = {},
) {
    val previewMessages = flowOf(
        PagingData.from(
            data = listOf(
                MessageUM.Outgoing.Text(
                    sourceMessageId = null,
                    id = "1",
                    text = "some text",
                    datetimeText = "12:10",
                    status = MessageStatusUM.Sent,
                    quote = MessageQuoteUM.Image(messageId = "4", filePath = "")
                        .takeIf { showReply },
                ),
                MessageUM.Incoming.Text(
                    sourceMessageId = null,
                    id = "2",
                    text = "some text 2",
                    datetimeText = "12:10",
                    senderName = "John",
                ),
                MessageUM.Outgoing.Image(
                    id = "3",
                    text = "image",
                    datetimeText = "12:11",
                    filePath = "",
                    status = MessageStatusUM.Sent,
                    quote = MessageQuoteUM.Text(messageId = "2", text = "some text 2")
                        .takeIf { showReply },
                ),
                MessageUM.Incoming.Image(
                    id = "4",
                    text = "image",
                    datetimeText = "12:11",
                    filePath = "",
                    senderName = "John",
                ),
            ),
        ),
    )
        .collectAsLazyPagingItems()

    AppTheme {
        GroupChatContent(
            modifier = Modifier.fillMaxSize(),
            state = GroupChatState(
                comments = if (withComments) mapOf(
                    "1" to CommentSummaryUM(3, true),
                    "2" to CommentSummaryUM(1, false),
                ) else emptyMap(),
                message = if (showReply) "A reply in progress" else "",
                replyQuote = MessageQuoteUM.Text(
                    messageId = "2",
                    text = "A long message selected for the reply above the input field.",
                ).takeIf { showReply },
                syncState = UiLceState.NotStarted,
                failedCommentDialog = failedComment?.let {
                    AlertDialogDescriptor(
                        content = failedCommentDialogContent(it),
                        positiveAction = {},
                        negativeAction = {},
                        dismissAction = {},
                    )
                },
                alertDialogDescriptor = if (showDeleteConfirmation) {
                    AlertDialogDescriptor(
                        content = deleteMessageDialogContent(),
                        positiveAction = {},
                        negativeAction = {},
                        dismissAction = {},
                    )
                } else {
                    null
                },
                fullscreenImage = null,
                messageMenuId = null,
                deletingMessageId = null,
                chatInfo = ChatInfoUM(
                    text = rawPrintableText(if (readOnly) "Read only" else "online 1/12"),
                    isReadOnly = readOnly,
                ),
            ),
            messages = previewMessages,
            onBackClicked = onBackClicked,
            onMessageEdited = {},
            onImagePicked = {},
            onSendMessageClicked = {},
            onSyncClicked = {},
            onMoreClicked = {},
            onCallClicked = {},
            onImageClicked = {},
            onFullscreenImageDismissed = {},
        )
    }
}

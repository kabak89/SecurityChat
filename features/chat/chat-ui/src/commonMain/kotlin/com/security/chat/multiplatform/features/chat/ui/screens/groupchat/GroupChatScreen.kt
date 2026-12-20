package com.security.chat.multiplatform.features.chat.ui.screens.groupchat

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.paging.LoadState
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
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
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.FullscreenImageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.IncomingImageMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.IncomingMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.MessageActionsComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.MessageQuoteComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.OutgoingImageMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.OutgoingMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.StickToNewestMessageEffect
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.SyncComponent
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component.rememberPhotoPickerLauncher
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.ChatInfoUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.MessageQuoteUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.MessageStatusUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.MessageUM
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import securitychat.common.icons_kit.generated.resources.Res
import securitychat.common.icons_kit.generated.resources.ic_attach
import securitychat.common.icons_kit.generated.resources.ic_back
import securitychat.common.icons_kit.generated.resources.ic_call
import securitychat.common.icons_kit.generated.resources.ic_info
import securitychat.common.icons_kit.generated.resources.ic_remove
import securitychat.common.icons_kit.generated.resources.ic_send
import securitychat.common.localization.generated.resources.group_chat_cancel_reply
import securitychat.common.localization.generated.resources.group_chat_removed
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
            events = vm.viewEvent,
            onBackClicked = if (showBackButton) component::onExitClicked else null,
            onMessageEdited = vm::onMessageEdited,
            onImagePicked = vm::onImagePicked,
            onSendMessageClicked = vm::onSendMessageClicked,
            onSyncClicked = vm::onSyncClicked,
            onMoreClicked = component::onMoreClicked,
            onCallClicked = component::onCallClicked,
            onImageClicked = vm::onImageClicked,
            onMessageClicked = vm::onMessageClicked,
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
    events: Flow<GroupChatEvent>,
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
    val backgroundPrimaryColor = AppTheme.colors.backgroundPrimary
    val hazeStyle = remember {
        HazeStyle(
            backgroundColor = backgroundPrimaryColor,
            tint = HazeTint(
                color = backgroundPrimaryColor.copy(alpha = 0.5f),
            ),
            blurRadius = 16.dp,
            fallbackTint = HazeTint(
                color = backgroundPrimaryColor.copy(alpha = 0.95f),
            ),
        )
    }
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
    val onVisibleMessageChanged by rememberUpdatedState(onNewestVisibleMessageChanged)
    DisposableEffect(Unit) {
        onDispose { onVisibleMessageChanged(null) }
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
            var toolbarHeight by remember { mutableStateOf(0) }
            var editMessageComponentHeight by remember { mutableStateOf(0) }
            val localDensity = LocalDensity.current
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

            LaunchedEffect(lazyListState, messages) {
                snapshotFlow {
                    lazyListState.layoutInfo.visibleItemsInfo
                        .filter { it.index in 0 until messages.itemCount }
                        .sortedBy { it.index }
                        .firstNotNullOfOrNull { item ->
                            messages.peek(item.index)?.id?.takeIf { it == item.key }
                        }
                }.collect { onVisibleMessageChanged(it) }
            }

            StickToNewestMessageEffect(
                lazyListState = lazyListState,
                messages = messages,
                enabled = quoteJumpId == null,
            )
            MessagesComponent(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState),
                toolbarHeight = with(localDensity) { toolbarHeight.toDp() },
                editMessageComponentHeight = with(localDensity) {
                    editMessageComponentHeight.toDp()
                },
                messages = messages,
                lazyListState = lazyListState,
                onImageClicked = onImageClicked,
                sharedTransitionScope = this@SharedTransitionLayout,
                fullscreenMessageId = fullscreenImage?.messageId,
                messageMenuId = state.messageMenuId,
                deletingMessageId = state.deletingMessageId,
                onMessageClicked = onMessageClicked,
                onMessageMenuDismissed = onMessageMenuDismissed,
                onDeleteMessageClicked = onDeleteMessageClicked,
                onReplyClicked = onReplyClicked,
                onQuoteClicked = onQuoteClicked,
            )
            val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Toolbar(
                modifier = Modifier
                    .fillMaxWidth()
                    .hazeEffect(
                        state = hazeState,
                        style = hazeStyle,
                    )
                    .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding())
                    .onGloballyPositioned {
                        val topPaddingInPixels = with(localDensity) {
                            statusBarHeight.toPx()
                        }.toInt()
                        toolbarHeight = it.size.height + topPaddingInPixels
                    },
                state = state,
                onBackClicked = onBackClicked,
                onSyncClicked = onSyncClicked,
                onMoreClicked = onMoreClicked,
                onCallClicked = onCallClicked,
            )
            val isImeVisible = WindowInsets.ime.asPaddingValues().calculateBottomPadding() != 0.dp
            val editPanelBottomPadding = if (isImeVisible) {
                0.dp
            } else {
                WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            }
            val animatedPadding by animateDpAsState(
                targetValue = editPanelBottomPadding,
                label = "editPanelBottomPadding",
            )
            val panelModifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .hazeEffect(
                    state = hazeState,
                    style = hazeStyle,
                )
                .background(AppTheme.colors.backgroundSecondary.copy(alpha = 0.5f))
                .padding(bottom = animatedPadding)
                .onGloballyPositioned {
                    val bottomPaddingInPixels = with(localDensity) {
                        editPanelBottomPadding.toPx()
                    }.toInt()
                    editMessageComponentHeight = it.size.height + bottomPaddingInPixels
                }
            if (state.chatInfo.isReadOnly) {
                Text(
                    modifier = panelModifier.padding(16.dp),
                    text = stringResource(StringRes.group_chat_removed),
                    color = AppTheme.colors.textPrimary,
                    textAlign = TextAlign.Center,
                )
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
            if (state.alertDialogDescriptor != null) {
                AlertDialogComponent(
                    content = state.alertDialogDescriptor.content,
                    onDismissRequest = state.alertDialogDescriptor.dismissAction,
                    onPositiveButtonClicked = state.alertDialogDescriptor.positiveAction,
                    onNegativeButtonClicked = state.alertDialogDescriptor.negativeAction,
                    hazeState = hazeState,
                )
            }
        }
    }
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
private fun MessagesComponent(
    modifier: Modifier = Modifier,
    toolbarHeight: Dp,
    editMessageComponentHeight: Dp,
    messages: LazyPagingItems<MessageUM>,
    lazyListState: LazyListState,
    onImageClicked: (message: MessageUM) -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    fullscreenMessageId: String?,
    messageMenuId: String?,
    deletingMessageId: String?,
    onMessageClicked: (MessageUM) -> Unit,
    onMessageMenuDismissed: () -> Unit,
    onDeleteMessageClicked: () -> Unit,
    onReplyClicked: (MessageUM) -> Unit,
    onQuoteClicked: (String) -> Unit,
) {
    val messageAnimations = rememberMessageAnimations(messages)
    LazyColumn(
        modifier = modifier,
        state = lazyListState,
        reverseLayout = true,
        contentPadding = PaddingValues(top = toolbarHeight, bottom = editMessageComponentHeight),
        content = {
            items(
                count = messages.itemCount,
                key = messages.itemKey { it.id },
                contentType = messages.itemContentType { message ->
                    when (message) {
                        is MessageUM.Incoming.Image -> "incoming_image"
                        is MessageUM.Incoming.Text -> "incoming_text"
                        is MessageUM.Outgoing.Image -> "outgoing_image"
                        is MessageUM.Outgoing.Text -> "outgoing_text"
                        is MessageUM.Nothing -> "nothing"
                    }
                },
            ) { index ->
                val message = messages[index] ?: return@items
                if (message is MessageUM.Nothing) return@items
                val showSenderName = if (message is MessageUM.Incoming) {
                    val previous = if (index + 1 < messages.itemCount) {
                        messages.peek(index + 1)
                    } else {
                        null
                    }
                    (previous as? MessageUM.Incoming)?.senderName != message.senderName
                } else {
                    false
                }

                MessageActionsComponent(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(messageAnimations[message.id] ?: Modifier),
                    expanded = messageMenuId == message.id,
                    enabled = deletingMessageId == null || message is MessageUM.Incoming,
                    onClicked = { onMessageClicked(message) },
                    onDismiss = onMessageMenuDismissed,
                    onReplyClicked = { onReplyClicked(message) },
                    onDeleteClicked = onDeleteMessageClicked.takeIf { message is MessageUM.Outgoing },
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
            }
        },
    )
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
        Row {
            val textSecondaryColor = AppTheme.colors.textSecondary
            val placeholderColor = remember { textSecondaryColor.copy(alpha = 0.3f) }
            TextField(
                modifier = Modifier
                    .weight(1f),
                value = message,
                maxLines = 3,
                onValueChange = onMessageEdited,
                placeholder = {
                    Text("Message")
                },
                colors = TextFieldDefaults.colors().copy(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedTextColor = AppTheme.colors.textSecondary,
                    unfocusedTextColor = AppTheme.colors.textSecondary,
                    cursorColor = AppTheme.colors.element,
                    focusedPlaceholderColor = placeholderColor,
                    unfocusedPlaceholderColor = placeholderColor,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                shape = RectangleShape,
                textStyle = AppTheme.typography.body,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                modifier = Modifier
                    .align(alignment = Alignment.CenterVertically),
            ) {
                IconButton(
                    modifier = Modifier
                        .size(48.dp),
                    onClick = onAttachClicked,
                    content = {
                        Icon(
                            modifier = Modifier
                                .size(32.dp),
                            imageVector = vectorResource(Res.drawable.ic_attach),
                            tint = AppTheme.colors.element,
                            contentDescription = null,
                        )
                    },
                )
                IconButton(
                    modifier = Modifier
                        .size(48.dp),
                    onClick = onSendMessageClicked,
                    content = {
                        Icon(
                            modifier = Modifier
                                .size(32.dp),
                            imageVector = vectorResource(Res.drawable.ic_send),
                            tint = AppTheme.colors.element,
                            contentDescription = null,
                        )
                    },
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }
    }
}

@Composable
private fun GroupChatPreview(
    showDeleteConfirmation: Boolean,
    showReply: Boolean = false,
    readOnly: Boolean = false,
    onBackClicked: (() -> Unit)? = {},
) {
    val previewMessages = flowOf(
        PagingData.from(
            data = listOf(
                MessageUM.Outgoing.Text(
                    id = "1",
                    text = "some text",
                    datetimeText = "12:10",
                    status = MessageStatusUM.Sent,
                    quote = MessageQuoteUM.Image(messageId = "4", filePath = "")
                        .takeIf { showReply },
                ),
                MessageUM.Incoming.Text(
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
                message = if (showReply) "A reply in progress" else "",
                replyQuote = MessageQuoteUM.Text(
                    messageId = "2",
                    text = "A long message selected for the reply above the input field.",
                ).takeIf { showReply },
                syncState = UiLceState.NotStarted,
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
            events = emptyFlow(),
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

@Composable
private fun rememberMessageAnimations(messages: LazyPagingItems<MessageUM>): Map<String, Modifier> {
    val animations = remember(messages) { mutableStateMapOf<String, Modifier>() }
    LaunchedEffect(messages) {
        var newestId = messages.itemSnapshotList.items.firstOrNull()?.id
        snapshotFlow {
            messages.itemSnapshotList.items.takeIf {
                messages.loadState.prepend.endOfPaginationReached
            }
        }
            .filterNotNull()
            .onEach { items ->
                val added = newestId?.let { id -> items.indexOfFirst { it.id == id } } ?: items.size
                newestId = items.firstOrNull()?.id
                if (added <= 0) return@onEach

                val ids = items.take(added).map { it.id }
                val opacity = Animatable(0f)
                val fade = Modifier.graphicsLayer { alpha = opacity.value }
                ids.forEach { animations[it] = fade }
                this@LaunchedEffect.launch {
                    opacity.animateTo(1f, tween(durationMillis = 300))
                    ids.forEach { animations.remove(it) }
                }
            }
            .launchIn(this)
    }
    return animations
}

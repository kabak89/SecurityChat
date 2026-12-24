package com.security.chat.multiplatform.features.chat.ui.screens.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemContentType
import androidx.paging.compose.itemKey
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import com.security.chat.multiplatform.features.chat.ui.screens.common.component.IncomingMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.common.component.StickToNewestMessageEffect
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageUM
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

@Composable
internal fun MessageFeedLayout(
    modifier: Modifier,
    messages: LazyPagingItems<MessageUM>,
    hazeState: HazeState,
    onNewestVisibleMessageChanged: (String?) -> Unit,
    lazyListState: LazyListState = rememberLazyListState(),
    stickToNewest: Boolean = true,
    toolbar: @Composable (Modifier) -> Unit,
    input: @Composable (Modifier) -> Unit,
    messageContent: @Composable (message: MessageUM, showSenderName: Boolean, animation: Modifier) -> Unit,
) {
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
    val onVisibleMessageChanged by rememberUpdatedState(onNewestVisibleMessageChanged)
    DisposableEffect(Unit) {
        onDispose { onVisibleMessageChanged(null) }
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
        enabled = stickToNewest,
    )

    Box(modifier = modifier.fillMaxSize()) {
        var toolbarHeight by remember { mutableStateOf(0) }
        var editMessageComponentHeight by remember { mutableStateOf(0) }
        val localDensity = LocalDensity.current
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
            messageContent = messageContent,
        )
        val statusBarHeight = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        toolbar(
            Modifier
                .fillMaxWidth()
                .hazeEffect(
                    state = hazeState,
                    style = hazeStyle,
                )
                .padding(top = statusBarHeight)
                .onGloballyPositioned {
                    val topPaddingInPixels = with(localDensity) {
                        statusBarHeight.toPx()
                    }.toInt()
                    toolbarHeight = it.size.height + topPaddingInPixels
                },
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
        input(panelModifier)
    }
}

@Preview
@Composable
internal fun MessageFeedLayoutPreview() {
    val messages = flowOf(
        PagingData.from(
            listOf<MessageUM>(
                MessageUM.Incoming.Text(
                    id = "1",
                    sourceMessageId = null,
                    text = "See you tomorrow!",
                    datetimeText = "12:10",
                    senderName = "John",
                    quote = null,
                ),
            ),
        ),
    )
    AppTheme {
        MessageFeedLayout(
            modifier = Modifier.background(AppTheme.colors.backgroundPrimary),
            messages = messages.collectAsLazyPagingItems(),
            hazeState = rememberHazeState(),
            onNewestVisibleMessageChanged = {},
            toolbar = { modifier ->
                Text(
                    modifier = modifier.padding(16.dp),
                    text = "Weekend plans",
                    style = AppTheme.typography.title,
                    color = AppTheme.colors.textPrimary,
                )
            },
            input = { modifier -> ReadOnlyMessagePanel(modifier) },
        ) { message, showSenderName, animation ->
            if (message is MessageUM.Incoming.Text) {
                IncomingMessageComponent(
                    modifier = Modifier.fillMaxWidth().then(animation),
                    message = message,
                    showSenderName = showSenderName,
                )
            }
        }
    }
}

@Composable
private fun MessagesComponent(
    modifier: Modifier,
    toolbarHeight: Dp,
    editMessageComponentHeight: Dp,
    messages: LazyPagingItems<MessageUM>,
    lazyListState: LazyListState,
    messageContent: @Composable (MessageUM, Boolean, Modifier) -> Unit,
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

                messageContent(message, showSenderName, messageAnimations[message.id] ?: Modifier)
            }
        },
    )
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

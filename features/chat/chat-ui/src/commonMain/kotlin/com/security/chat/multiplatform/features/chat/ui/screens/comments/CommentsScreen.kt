package com.security.chat.multiplatform.features.chat.ui.screens.comments

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.Screen
import com.security.chat.multiplatform.common.core.ui.entity.rawPrintableText
import com.security.chat.multiplatform.common.core.ui.entity.resPrintableText
import com.security.chat.multiplatform.common.core.ui.entity.resolve
import com.security.chat.multiplatform.common.icons.kit.DrawableRes
import com.security.chat.multiplatform.common.ui.kit.components.CenterContent
import com.security.chat.multiplatform.common.ui.kit.components.SideContent
import com.security.chat.multiplatform.common.ui.kit.components.ToolbarComponent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogComponent
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogContent
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import com.security.chat.multiplatform.features.chat.component.api.CommentsComponent
import com.security.chat.multiplatform.features.chat.ui.screens.common.MessageFeedLayout
import com.security.chat.multiplatform.features.chat.ui.screens.common.MessageInput
import com.security.chat.multiplatform.features.chat.ui.screens.common.ReadOnlyMessagePanel
import com.security.chat.multiplatform.features.chat.ui.screens.common.component.IncomingMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.common.component.OutgoingMessageComponent
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageStatusUM
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageUM
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.stringResource
import securitychat.common.icons_kit.generated.resources.ic_back
import securitychat.common.localization.generated.resources.comments_hint
import securitychat.common.localization.generated.resources.comments_source_missing
import securitychat.common.localization.generated.resources.common_close

@Composable
internal fun CommentsScreen(component: CommentsComponent) {
    Screen(
        component = component,
        screenName = "CommentsScreen",
    ) { state: CommentsState, vm: CommentsViewModel ->
        CommentsContent(
            modifier = Modifier.fillMaxSize().imePadding(),
            state = state,
            messages = vm.messages.collectAsLazyPagingItems(),
            onBackClicked = component::onExitClicked,
            onMessageEdited = vm::onMessageEdited,
            onSendMessageClicked = vm::onSendMessageClicked,
            onNewestVisibleMessageChanged = vm::onNewestVisibleMessageChanged,
        )
    }
}

@Preview
@Composable
internal fun CommentsScreenPreview() {
    val messages = flowOf(
        PagingData.from(
            listOf<MessageUM>(
                MessageUM.Outgoing.Text(
                    sourceMessageId = "source",
                    id = "1",
                    text = "some text",
                    datetimeText = "12:10",
                    status = MessageStatusUM.Sent,
                    quote = null,
                ),
                MessageUM.Incoming.Text(
                    sourceMessageId = "source",
                    id = "2",
                    text = "some text 2",
                    datetimeText = "12:10",
                    senderName = "John",
                    quote = null,
                ),
            ),
        ),
    )
    AppTheme {
        CommentsContent(
            modifier = Modifier.fillMaxSize(),
            state = CommentsState(
                title = rawPrintableText("First line of the original message"),
                source = SourceStatus.Available,
                message = "",
                isReadOnly = false,
            ),
            messages = messages.collectAsLazyPagingItems(),
            onBackClicked = {},
            onMessageEdited = {},
            onSendMessageClicked = {},
            onNewestVisibleMessageChanged = {},
        )
    }
}

@Composable
private fun CommentsContent(
    modifier: Modifier,
    state: CommentsState,
    messages: LazyPagingItems<MessageUM>,
    onBackClicked: () -> Unit,
    onMessageEdited: (String) -> Unit,
    onSendMessageClicked: () -> Unit,
    onNewestVisibleMessageChanged: (String?) -> Unit,
) {
    val hazeState = rememberHazeState()
    MessageFeedLayout(
        modifier = modifier.background(AppTheme.colors.backgroundPrimary),
        messages = messages,
        hazeState = hazeState,
        onNewestVisibleMessageChanged = onNewestVisibleMessageChanged,
        toolbar = { toolbarModifier ->
            CommentsToolbar(
                modifier = toolbarModifier,
                title = state.title.resolve(),
                onBackClicked = onBackClicked,
            )
        },
        input = { panelModifier ->
            when {
                state.source != SourceStatus.Available -> Unit
                state.isReadOnly -> ReadOnlyMessagePanel(panelModifier)
                else -> MessageInput(
                    modifier = panelModifier,
                    message = state.message,
                    hint = stringResource(StringRes.comments_hint),
                    onMessageEdited = onMessageEdited,
                    onSendMessageClicked = onSendMessageClicked,
                )
            }
        },
    ) { message, showSenderName, animation ->
        when (message) {
            is MessageUM.Incoming.Text -> IncomingMessageComponent(
                modifier = Modifier.fillMaxWidth().then(animation),
                message = message,
                showSenderName = showSenderName,
            )

            is MessageUM.Outgoing.Text -> OutgoingMessageComponent(
                modifier = Modifier.fillMaxWidth().then(animation),
                message = message,
            )

            else -> Unit
        }
    }
    if (state.source == SourceStatus.Unavailable) {
        AlertDialogComponent(
            hazeState = hazeState,
            content = AlertDialogContent(
                title = resPrintableText(StringRes.comments_source_missing),
                positiveButtonText = resPrintableText(StringRes.common_close),
            ),
            onDismissRequest = onBackClicked,
            onPositiveButtonClicked = onBackClicked,
        )
    }
}

@Composable
private fun CommentsToolbar(
    modifier: Modifier,
    title: String,
    onBackClicked: () -> Unit,
) {
    ToolbarComponent(
        modifier = modifier,
        startContent = SideContent.Button(icon = DrawableRes.ic_back, onClicked = onBackClicked),
        centerContent = CenterContent.Custom(
            content = {
                Box(
                    modifier = Modifier.fillMaxHeight().padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = AppTheme.typography.title,
                        color = AppTheme.colors.textPrimary,
                    )
                }
            },
        ),
        endContent = null,
    )
}

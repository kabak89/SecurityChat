package com.security.chat.multiplatform.features.chat.ui.screens.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import securitychat.common.icons_kit.generated.resources.Res
import securitychat.common.icons_kit.generated.resources.ic_attach
import securitychat.common.icons_kit.generated.resources.ic_send
import securitychat.common.localization.generated.resources.comments_hint
import securitychat.common.localization.generated.resources.group_chat_removed

@Composable
internal fun MessageInput(
    modifier: Modifier = Modifier,
    message: String,
    hint: String,
    onMessageEdited: (String) -> Unit,
    onSendMessageClicked: () -> Unit,
    onAttachClicked: (() -> Unit)? = null,
) {
    Row(modifier = modifier) {
        val textSecondaryColor = AppTheme.colors.textSecondary
        val placeholderColor = remember { textSecondaryColor.copy(alpha = 0.3f) }
        TextField(
            modifier = Modifier
                .weight(1f),
            value = message,
            maxLines = 3,
            onValueChange = onMessageEdited,
            placeholder = {
                Text(hint)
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
            if (onAttachClicked != null) {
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
            }
            IconButton(
                modifier = Modifier
                    .size(48.dp)
                    .testTag("send_text"),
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

@Composable
internal fun ReadOnlyMessagePanel(modifier: Modifier) {
    Text(
        modifier = modifier.padding(16.dp),
        text = stringResource(StringRes.group_chat_removed),
        color = AppTheme.colors.textPrimary,
        textAlign = TextAlign.Center,
    )
}

@Preview
@Composable
internal fun MessageInputPreview() {
    AppTheme {
        Column(Modifier.background(AppTheme.colors.backgroundPrimary)) {
            MessageInput(
                message = "See you tomorrow!\nWhat time works for you?",
                hint = "Message",
                onMessageEdited = {},
                onSendMessageClicked = {},
                onAttachClicked = {},
            )
            MessageInput(
                message = "",
                hint = stringResource(StringRes.comments_hint),
                onMessageEdited = {},
                onSendMessageClicked = {},
            )
        }
    }
}

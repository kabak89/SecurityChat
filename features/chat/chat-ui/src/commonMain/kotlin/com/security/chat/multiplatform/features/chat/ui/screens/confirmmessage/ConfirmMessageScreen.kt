package com.security.chat.multiplatform.features.chat.ui.screens.confirmmessage

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.ui.kit.components.ButtonContent
import com.security.chat.multiplatform.common.ui.kit.components.ButtonPrimary
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import org.jetbrains.compose.resources.stringResource
import securitychat.common.localization.generated.resources.common_cancel
import securitychat.common.localization.generated.resources.common_close
import securitychat.common.localization.generated.resources.confirm_message_error
import securitychat.common.localization.generated.resources.confirm_message_recipient
import securitychat.common.localization.generated.resources.confirm_message_send
import securitychat.common.localization.generated.resources.confirm_message_title

@Composable
public fun ConfirmMessageScreen(
    username: String,
    text: String,
    isSending: Boolean,
    hasFailed: Boolean,
    onSend: () -> Unit,
    onCancel: () -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize()
            .background(AppTheme.colors.backgroundPrimary)
            .systemBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (hasFailed) {
                Text(
                    text = stringResource(StringRes.confirm_message_error),
                    style = AppTheme.typography.title2,
                    color = AppTheme.colors.error,
                )
                ButtonPrimary(
                    modifier = Modifier.align(Alignment.End),
                    content = ButtonContent.Text(stringResource(StringRes.common_close)),
                    onClicked = onCancel,
                )
                return@Column
            }
            Text(
                text = stringResource(StringRes.confirm_message_title),
                style = AppTheme.typography.title,
            )
            Text(
                text = stringResource(StringRes.confirm_message_recipient, username),
                style = AppTheme.typography.title2,
            )
            Text(
                text = text,
                style = AppTheme.typography.body,
                modifier = Modifier.fillMaxWidth()
                    .background(
                        color = AppTheme.colors.backgroundSecondary.copy(alpha = 0.18f),
                        shape = AppTheme.shapes.roundedRectangle16,
                    )
                    .padding(16.dp),
            )
            Row(
                modifier = Modifier.align(Alignment.End),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel, enabled = !isSending) {
                    Text(
                        text = stringResource(StringRes.common_cancel),
                        color = AppTheme.colors.textSecondary,
                    )
                }
                ButtonPrimary(
                    content = if (isSending) {
                        ButtonContent.Loading
                    } else {
                        ButtonContent.Text(stringResource(StringRes.confirm_message_send))
                    },
                    enabled = !isSending,
                    onClicked = onSend,
                )
            }
        }
    }
}

@Preview
@Composable
internal fun ConfirmMessageScreenPreview() {
    AppTheme {
        ConfirmMessageScreen(
            username = "Alex",
            text = "I'm running 15 minutes late. See you at the café!",
            isSending = false,
            hasFailed = false,
            onSend = {},
            onCancel = {},
        )
    }
}

@Preview
@Composable
internal fun ConfirmMessageErrorPreview() {
    AppTheme(useDarkTheme = true) {
        ConfirmMessageScreen(
            username = "Alex",
            text = "Hello",
            isSending = false,
            hasFailed = true,
            onSend = {},
            onCancel = {},
        )
    }
}

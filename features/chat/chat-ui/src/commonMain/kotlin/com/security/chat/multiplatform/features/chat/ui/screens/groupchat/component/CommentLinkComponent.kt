package com.security.chat.multiplatform.features.chat.ui.screens.groupchat.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.icons.kit.DrawableRes
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.CommentSummaryUM
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.jetbrains.compose.resources.vectorResource
import securitychat.common.icons_kit.generated.resources.ic_back
import securitychat.common.localization.generated.resources.Res
import securitychat.common.localization.generated.resources.group_chat_comment_count
import securitychat.common.localization.generated.resources.group_chat_unread_comments

@Composable
internal fun CommentLinkComponent(
    summary: CommentSummaryUM,
    outgoing: Boolean,
    onClick: () -> Unit,
) {
    val unread = stringResource(StringRes.group_chat_unread_comments)
    val count = summary.count.toInt()
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
    ) {
        Row(
            modifier = Modifier
                .testTag("message_comments")
                .semantics { if (summary.hasUnread) stateDescription = unread }
                .clickable(onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = pluralStringResource(Res.plurals.group_chat_comment_count, count, count),
                color = AppTheme.colors.textSecondary,
                style = AppTheme.typography.annotation,
            )
            if (summary.hasUnread) {
                Spacer(
                    modifier = Modifier
                        .size(8.dp)
                        .background(AppTheme.colors.accent, AppTheme.shapes.circle)
                        .testTag("message_comments_unread"),
                )
            }
            Icon(
                modifier = Modifier.size(16.dp).rotate(180f),
                imageVector = vectorResource(DrawableRes.ic_back),
                tint = AppTheme.colors.textSecondary,
                contentDescription = null,
            )
        }
    }
}

@Preview
@Composable
internal fun CommentLinkPreview(useDarkTheme: Boolean = false) {
    AppTheme(useDarkTheme = useDarkTheme) {
        Column(Modifier.background(AppTheme.colors.backgroundPrimary)) {
            CommentLinkComponent(
                summary = CommentSummaryUM(5, true),
                outgoing = false,
                onClick = {},
            )
            CommentLinkComponent(
                summary = CommentSummaryUM(1, false),
                outgoing = true,
                onClick = {},
            )
        }
    }
}

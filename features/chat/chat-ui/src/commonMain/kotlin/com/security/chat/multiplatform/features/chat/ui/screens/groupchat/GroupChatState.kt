package com.security.chat.multiplatform.features.chat.ui.screens.groupchat

import androidx.compose.runtime.Immutable
import com.security.chat.multiplatform.common.core.ui.entity.UiLceState
import com.security.chat.multiplatform.common.ui.kit.components.alertdialog.AlertDialogDescriptor
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageQuoteUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.ChatInfoUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.CommentSummaryUM
import com.security.chat.multiplatform.features.chat.ui.screens.groupchat.entity.FullscreenImageUM

@Immutable
internal data class GroupChatState(
    val comments: Map<String, CommentSummaryUM>,
    val message: String,
    val syncState: UiLceState,
    val alertDialogDescriptor: AlertDialogDescriptor?,
    val failedCommentDialog: AlertDialogDescriptor?,
    val fullscreenImage: FullscreenImageUM?,
    val chatInfo: ChatInfoUM,
    val messageMenuId: String?,
    val deletingMessageId: String?,
    val replyQuote: MessageQuoteUM? = null,
)

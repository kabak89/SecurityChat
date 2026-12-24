package com.security.chat.multiplatform.features.chat.ui.screens.comments

import androidx.compose.runtime.Immutable
import com.security.chat.multiplatform.common.core.ui.entity.PrintableText

@Immutable
internal data class CommentsState(
    val title: PrintableText,
    val source: SourceStatus,
    val message: String,
    val isReadOnly: Boolean,
) {
    val canSend: Boolean get() = source == SourceStatus.Available && !isReadOnly
}

@Immutable
internal enum class SourceStatus {
    Loading,
    Available,
    Unavailable,
}

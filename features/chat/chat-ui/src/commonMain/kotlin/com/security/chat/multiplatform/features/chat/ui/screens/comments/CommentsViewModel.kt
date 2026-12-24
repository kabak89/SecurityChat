package com.security.chat.multiplatform.features.chat.ui.screens.comments

import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import com.security.chat.multiplatform.common.analytics.Analytics
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.BaseViewModel
import com.security.chat.multiplatform.common.core.ui.entity.PrintableText
import com.security.chat.multiplatform.common.core.ui.entity.UiLceState
import com.security.chat.multiplatform.common.core.ui.entity.rawPrintableText
import com.security.chat.multiplatform.common.core.ui.entity.resPrintableText
import com.security.chat.multiplatform.features.chat.domain.CommentsModel
import com.security.chat.multiplatform.features.chat.domain.entity.CommentSource
import com.security.chat.multiplatform.features.chat.ui.screens.common.MessageFeedPresenter
import com.security.chat.multiplatform.features.chat.ui.screens.common.entity.MessageUM
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import securitychat.common.localization.generated.resources.comments_photo
import securitychat.common.localization.generated.resources.comments_title

internal class CommentsViewModel(
    private val commentsModel: CommentsModel,
    analytics: Analytics,
) : BaseViewModel<CommentsState, Nothing>() {
    private val feed = MessageFeedPresenter(
        model = commentsModel,
        scope = viewModelScope,
        analytics = analytics,
    )

    val messages: Flow<PagingData<MessageUM>> = feed.messages

    override fun createInitialState(): CommentsState {
        return CommentsState(
            title = resPrintableText(StringRes.comments_title),
            source = SourceStatus.Loading,
            message = "",
            isReadOnly = false,
        )
    }

    override fun onPostStart() {
        super.onPostStart()
        feed.observeVisibleMessages(viewActivable.activeFlow)
        feed.draftText
            .onEach { text -> updateState { it.copy(message = text) } }
            .launchIn(viewModelScope)
        commentsModel.readOnlyFlow()
            .onEach { readOnly -> updateState { it.copy(isReadOnly = readOnly) } }
            .launchIn(viewModelScope)

        feed.syncState
            .flatMapLatest { sync ->
                commentsModel.commentSource().map { source -> source to sync }
            }
            .onEach { (source, sync) ->
                updateState { state ->
                    when {
                        source != null -> state.copy(
                            source = SourceStatus.Available,
                            title = source.title(),
                        )

                        state.source == SourceStatus.Available || sync == UiLceState.Ready || sync is UiLceState.Error ->
                            state.copy(
                                source = SourceStatus.Unavailable,
                                title = resPrintableText(StringRes.comments_title),
                            )

                        else -> state
                    }
                }
            }
            .launchIn(viewModelScope)
    }

    override fun onViewActive() {
        commentsModel.onViewActive()
        super.onViewActive()
    }

    override fun onViewInactive() {
        commentsModel.onViewInactive()
        super.onViewInactive()
    }

    fun onNewestVisibleMessageChanged(messageId: String?) {
        feed.onNewestVisibleMessageChanged(messageId)
    }

    fun onMessageEdited(text: String) {
        if (currentViewState.canSend) feed.onMessageEdited(text)
    }

    fun onSendMessageClicked() {
        if (currentViewState.canSend) feed.sendMessage()
    }
}

private fun CommentSource.title(): PrintableText {
    val firstLine = text ?: return resPrintableText(StringRes.comments_photo)
    return if (firstLine.isBlank()) {
        resPrintableText(StringRes.comments_title)
    } else {
        rawPrintableText(firstLine)
    }
}

package com.security.chat.multiplatform.features.chat.domain

import com.security.chat.multiplatform.features.chat.domain.entity.MessageQuote
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

public class ChatDraft(restoring: Boolean = false) {
    private val current = MutableStateFlow(State(pendingShare = if (restoring) "" else null))
    public val state: StateFlow<State> = current.asStateFlow()

    public fun setText(text: String) {
        current.update {
            it.copy(text = text, textRevision = it.textRevision + 1, immediate = text.isEmpty())
        }
    }

    public fun setReply(quote: MessageQuote?) {
        current.update {
            it.copy(
                replyQuote = quote,
                replyRevision = it.replyRevision + 1,
                immediate = quote == null,
            )
        }
    }

    public fun appendSharedText(text: String) {
        current.update {
            if (it.pendingShare == null) {
                it.copy(text = joinText(it.text, text), immediate = true)
            } else {
                it.copy(pendingShare = joinText(it.pendingShare, text), immediate = true)
            }
        }
    }

    /** Only untouched fields may be populated by a late storage read. */
    public fun restore(text: String, replyQuote: MessageQuote?) {
        current.update {
            val message = if (it.textRevision == 0L) text else it.text
            it.copy(
                text = joinText(message, it.pendingShare.orEmpty()),
                replyQuote = if (it.replyRevision == 0L) replyQuote else it.replyQuote,
                pendingShare = null,
            )
        }
    }

    public fun sent(snapshot: State, clearText: Boolean) {
        current.update {
            val clearReply = it.replyRevision == snapshot.replyRevision &&
                    it.replyQuote == snapshot.replyQuote
            val clearMessage = clearText && it.textRevision == snapshot.textRevision &&
                    it.text == snapshot.text
            it.copy(
                text = if (clearMessage) "" else it.text,
                textRevision = if (clearMessage) it.textRevision + 1 else it.textRevision,
                replyQuote = if (clearReply) null else it.replyQuote,
                replyRevision = if (clearReply) it.replyRevision + 1 else it.replyRevision,
                immediate = true,
            )
        }
    }

    public fun flush() {
        current.update { it.copy(immediate = true, flushId = it.flushId + 1) }
    }

    public fun clear() {
        current.value = State()
    }

    private fun joinText(first: String, second: String): String {
        return when {
            first.isEmpty() -> second
            second.isEmpty() -> first
            else -> "$first\n$second"
        }
    }

    public data class State(
        val text: String = "",
        val replyQuote: MessageQuote? = null,
        /** Hold shared text until restoration so a quick send cannot discard an unseen draft. */
        internal val pendingShare: String? = null,
        internal val textRevision: Long = 0,
        internal val replyRevision: Long = 0,
        internal val flushId: Long = 0,
        val immediate: Boolean = false,
    )
}

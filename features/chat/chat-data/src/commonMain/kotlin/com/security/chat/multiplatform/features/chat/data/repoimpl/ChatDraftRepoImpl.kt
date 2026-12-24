package com.security.chat.multiplatform.features.chat.data.repoimpl

import com.security.chat.multiplatform.common.core.files.FileManager
import com.security.chat.multiplatform.common.log.Log
import com.security.chat.multiplatform.features.chat.data.mapper.toQuote
import com.security.chat.multiplatform.features.chat.data.storage.ChatDraftStorage
import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chat.data.storage.entity.ChatDraftSM
import com.security.chat.multiplatform.features.chat.domain.ChatDraft
import com.security.chat.multiplatform.features.chat.domain.repo.ChatDraftRepo
import com.security.chat.multiplatform.features.user.data.storage.UserStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

internal class ChatDraftRepoImpl(
    private val storage: ChatDraftStorage,
    private val chatStorage: ChatStorage,
    private val userStorage: UserStorage,
    private val fileManager: FileManager,
    private val appScope: CoroutineScope,
) : ChatDraftRepo {

    private val sessions = MutableStateFlow<Map<Key, Session>>(emptyMap())

    override fun open(chatId: String, owner: CoroutineScope, sourceMessageId: String?): ChatDraft {
        val draftId = if (sourceMessageId == null) chatId else threadKey(chatId, sourceMessageId)
        val key = Key(userStorage.sessionUserId.value, draftId)
        val active = sessions.updateAndGet { current ->
            val existing = current[key]
            val session = if (existing == null) {
                Session(Writer(key), 1)
            } else {
                existing.copy(owners = existing.owners + 1)
            }
            current + (key to session)
        }.getValue(key)
        val writer = active.writer
        writer.job.start()
        owner.coroutineContext.job.invokeOnCompletion {
            sessions.update { current ->
                val session = current[key]
                if (session?.writer !== writer) return@update current
                current + (key to session.copy(owners = session.owners - 1))
            }
            writer.draft.flush()
        }
        return writer.draft
    }

    override suspend fun clearAll() {
        val closed = sessions.getAndUpdate { emptyMap() }
        closed.values.forEach {
            it.writer.job.cancelAndJoin()
            it.writer.draft.clear()
        }
        try {
            storage.clearAll()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            Log.e("Could not clear encrypted chat drafts on sign-out")
        }
    }

    override suspend fun removeThread(chatId: String, sourceMessageId: String) {
        val userId = userStorage.sessionUserId.value ?: return
        val key = Key(userId, threadKey(chatId, sourceMessageId))
        val session = sessions.getAndUpdate { it - key }[key]
        session?.writer?.job?.cancelAndJoin()
        session?.writer?.draft?.clear()
        storage.saveDraft(userId = userId, chatId = key.chatId, draft = null)
    }

    private fun threadKey(chatId: String, sourceMessageId: String): String {
        return "comments:${chatId.length}:$chatId$sourceMessageId"
    }

    private data class Key(val userId: String?, val chatId: String)
    private data class Session(val writer: Writer, val owners: Int)

    /** A single writer keeps an immediate reopen ordered with the previous screen's last edit. */
    private inner class Writer(private val key: Key) {
        val draft = ChatDraft(restoring = key.userId != null)
        private var saved: ChatDraftSM? = null
        val job by lazy {
            appScope.launch(start = CoroutineStart.LAZY) {
                restore()
                watchChanges(this)
            }
        }

        private suspend fun restore() {
            val userId = key.userId ?: return
            val quote = try {
                saved = storage.getDraft(userId, key.chatId)
                saved?.replyToMessageId?.let {
                    chatStorage.getMessage(key.chatId, it)
                        ?.toQuote(fileManager.getImagesDirectoryPath())
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Log.e("Could not restore chat draft")
                null
            }
            draft.restore(saved?.text.orEmpty(), quote)
        }

        @OptIn(FlowPreview::class)
        private fun watchChanges(scope: CoroutineScope) {
            draft.state
                .debounce { if (it.immediate) 0L else 300L }
                .onEach { state ->
                    if (state !== draft.state.value) return@onEach
                    persist(state)
                    if (releaseIfUnused(state)) scope.coroutineContext.job.cancel()
                }
                .launchIn(scope)
        }

        private fun releaseIfUnused(state: ChatDraft.State): Boolean {
            val remaining = sessions.updateAndGet { current ->
                val session = current[key]
                val unused = session?.writer === this && session.owners == 0
                if (unused && state === draft.state.value) {
                    current - key
                } else {
                    current
                }
            }
            return remaining[key]?.writer !== this
        }

        private suspend fun persist(state: ChatDraft.State) {
            val userId = key.userId ?: return
            if (userStorage.sessionUserId.value != userId) return
            val draft = if (state.text.isEmpty() && state.replyQuote == null) {
                null
            } else {
                ChatDraftSM(state.text, state.replyQuote?.messageId)
            }
            if (draft == saved) return
            try {
                storage.saveDraft(userId = userId, chatId = key.chatId, draft = draft)
                saved = draft
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                Log.e("Could not persist chat draft")
            }
        }
    }
}

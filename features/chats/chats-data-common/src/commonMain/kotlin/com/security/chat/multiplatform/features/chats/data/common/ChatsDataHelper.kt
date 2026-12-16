package com.security.chat.multiplatform.features.chats.data.common

import com.security.chat.multiplatform.common.core.error.NetworkError
import com.security.chat.multiplatform.common.log.Log
import com.security.chat.multiplatform.features.chats.data.common.entity.ChatInfo
import com.security.chat.multiplatform.features.chats.data.common.mapper.toSM
import com.security.chat.multiplatform.features.chats.data.network.ChatsNetworkManager
import com.security.chat.multiplatform.features.chats.data.storage.ChatsStorage
import com.security.chat.multiplatform.features.chats.data.storage.entity.ChatSM
import com.security.chat.multiplatform.features.user.data.storage.UserStorage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

public fun interface ChatRemovalCleanup {
    public suspend fun discardUnsentAndUpdate(
        userId: String,
        chatIds: Set<String>,
        update: suspend () -> Unit,
    )
}

public interface ChatsDataHelper {

    public suspend fun fetchChatInfo(chatId: String)
    public fun getChatInfoFlow(chatId: String): Flow<ChatInfo?>
    public suspend fun getChatInfo(chatId: String): ChatInfo?
    public suspend fun updateChatInfo(request: suspend () -> ChatInfo)
    public suspend fun refreshChats()
    public fun syncMemberships(): Flow<Unit>
}

internal class ChatsDataHelperImpl(
    private val chatsStorage: ChatsStorage,
    private val chatsNetworkManager: ChatsNetworkManager,
    private val userStorage: UserStorage,
    private val removalCleanup: ChatRemovalCleanup,
) : ChatsDataHelper {

    private val syncMutex = Mutex()

    override suspend fun fetchChatInfo(chatId: String) {
        try {
            updateChatInfo {
                val response = chatsNetworkManager.getChatInfo(chatId)
                ChatInfo(
                    id = response.id,
                    authorId = response.authorId,
                    participantIds = response.participantIds,
                    membershipVersion = response.membershipVersion ?: 0L,
                    isReadOnly = false,
                )
            }
        } catch (error: NetworkError) {
            if (error.statusCode != 403) throw error
            refreshChats()
            if (chatsStorage.getChat(chatId)?.isReadOnly != true) throw error
        }
    }

    override fun getChatInfoFlow(chatId: String): Flow<ChatInfo?> {
        return chatsStorage.getChatFlow(chatId)
            .map { chat ->
                when (chat) {
                    is ChatSM.GroupChat -> ChatInfo(
                        id = chat.id,
                        authorId = chat.authorId,
                        participantIds = chat.members,
                        isReadOnly = chat.isReadOnly,
                        membershipVersion = chat.membershipVersion,
                    )

                    null -> null
                }
            }
    }

    override suspend fun getChatInfo(chatId: String): ChatInfo? {
        return chatsStorage.getChat(chatId)
            ?.let { chat ->
                ChatInfo(
                    id = chat.id,
                    authorId = chat.authorId,
                    participantIds = chat.members,
                    isReadOnly = chat.isReadOnly,
                    membershipVersion = chat.membershipVersion,
                )
            }
    }

    override suspend fun updateChatInfo(request: suspend () -> ChatInfo) {
        syncMutex.withLock {
            val userId = userStorage.getUserId() ?: return
            val chat = request()
            if (userStorage.getUserId() != userId) return
            val previous = chatsStorage.getChat(chat.id)
            val changed =
                previous?.isReadOnly == true || previous?.membershipVersion != chat.membershipVersion
            updateMemberships(
                userId = userId,
                discardFor = if (changed) setOf(chat.id) else emptySet(),
            ) {
                chatsStorage.saveChat(chat.toSM())
            }
        }
    }

    override suspend fun refreshChats() {
        syncMutex.withLock {
            val userId = userStorage.getUserId() ?: return
            val snapshot = chatsNetworkManager.getChats()
            if (userStorage.getUserId() != userId) return
            val removedIds = snapshot.removedGroupChatIds.orEmpty().toSet()
            val versions = chatsStorage.getActiveMembershipVersions()
            val discardFor = removedIds.intersect(versions.keys).toMutableSet()
            val chats = snapshot.groupChats.map { chat ->
                val version = chat.membershipVersion ?: 0L
                if (versions[chat.id] != version) discardFor += chat.id
                ChatSM.GroupChat(
                    id = chat.id,
                    authorId = chat.authorId,
                    members = chat.participantIds,
                    isReadOnly = false,
                    membershipVersion = version,
                )
            }
            updateMemberships(userId = userId, discardFor = discardFor) {
                chatsStorage.saveChats(chats = chats, removedChatIds = removedIds)
            }
        }
    }

    override fun syncMemberships(): Flow<Unit> {
        return userStorage.sessionUserId.flatMapLatest { userId ->
            if (userId == null) return@flatMapLatest emptyFlow()
            chatsNetworkManager.membershipChanges()
                .conflate()
                .map { refreshChats() }
                .retryWhen { error, attempt ->
                    Log.e(error, "Failed to refresh group memberships")
                    delay(1000L shl attempt.coerceAtMost(5).toInt())
                    true
                }
        }
    }

    private suspend fun updateMemberships(
        userId: String,
        discardFor: Set<String>,
        update: suspend () -> Unit,
    ) {
        if (userStorage.getUserId() != userId) return
        if (discardFor.isEmpty()) {
            update()
        } else {
            removalCleanup.discardUnsentAndUpdate(
                userId = userId,
                chatIds = discardFor,
                update = update,
            )
        }
    }
}

package com.security.chat.multiplatform.features.chats.data.repoimpl

import com.security.chat.multiplatform.common.core.error.AppError
import com.security.chat.multiplatform.common.core.network.ConnectivityObserver
import com.security.chat.multiplatform.common.log.Log
import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chats.data.common.ChatsDataHelper
import com.security.chat.multiplatform.features.chats.data.mapper.toDomain
import com.security.chat.multiplatform.features.chats.data.storage.ChatsStorage
import com.security.chat.multiplatform.features.chats.data.storage.entity.ChatSM
import com.security.chat.multiplatform.features.chats.domain.entity.Chat
import com.security.chat.multiplatform.features.chats.domain.entity.ChatMember
import com.security.chat.multiplatform.features.chats.domain.repo.ChatsRepo
import com.security.chat.multiplatform.features.user.data.storage.UserStorage
import com.security.chat.multiplatform.features.users.data.network.UsersNetworkManager
import com.security.chat.multiplatform.features.users.data.storage.UsersStorage
import com.security.chat.multiplatform.features.users.data.storage.entity.UserSM
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

internal class ChatsRepoImpl(
    private val userStorage: UserStorage,
    private val chatsStorage: ChatsStorage,
    private val chatsDataHelper: ChatsDataHelper,
    private val chatStorage: ChatStorage,
    private val usersStorage: UsersStorage,
    private val usersNetworkManager: UsersNetworkManager,
    private val connectivityObserver: ConnectivityObserver,
) : ChatsRepo {

    override fun getChatsListFlow(): Flow<List<Chat>> {
        return chatsStorage.getChatsFlow()
            .flatMapLatest { chatList ->
                if (chatList.isEmpty()) return@flatMapLatest kotlinx.coroutines.flow.flowOf(emptyList())

                val userIds = chatList.flatMap { chat ->
                    when (chat) {
                        is ChatSM.GroupChat -> chat.members + chat.authorId
                    }
                }.distinct()
                combine(userIds.map(usersStorage::getUserFlow)) { users ->
                    val cached = users.filterNotNull().associateBy { it.id }
                    val members = userIds.associateWith { id ->
                        val username = cached[id]?.name ?: fetchUsername(id)
                        ChatMember(id = id, username = username)
                    }
                    chatList.map { chat ->
                        when (chat) {
                            is ChatSM.GroupChat -> chat.toDomain(
                                members = chat.members.map(members::getValue),
                                author = members.getValue(chat.authorId),
                            )
                        }
                    }
                }
            }
            .combine(chatStorage.observeLastMessageTimestamps()) { chats, lastMessageTimestamps ->
                chats.sortedWith(
                    compareByDescending<Chat> { lastMessageTimestamps[it.id] == null }
                        .thenByDescending { lastMessageTimestamps[it.id] }
                        .thenBy { it.id },
                )
            }
            .combine(getUnreadCountsFlow()) { chats, unreadCounts ->
                chats.map { chat ->
                    chat.copy(unreadCount = unreadCounts[chat.id] ?: 0L)
                }
            }
            .distinctUntilChanged()
    }

    override suspend fun fetchChatsList() {
        chatsDataHelper.refreshChats()
    }

    override fun isConnectedToInternetFlow(): Flow<Boolean> {
        return connectivityObserver.isOnline
    }

    private fun getUnreadCountsFlow(): Flow<Map<String, Long>> {
        return flow {
            val userId = userStorage.getUserId()
            if (userId == null) {
                emit(emptyMap())
            } else {
                emitAll(chatStorage.observeUnreadCounts(userId))
            }
        }
    }

    private suspend fun fetchUsername(id: String): String {
        return try {
            val user = usersNetworkManager.getUser(id)
            usersStorage.saveUser(
                UserSM(id = user.userId, publicKey = user.publicKey, name = user.name),
            )
            user.name
        } catch (error: AppError) {
            Log.e(error, "Could not resolve a chat member name")
            id
        }
    }
}

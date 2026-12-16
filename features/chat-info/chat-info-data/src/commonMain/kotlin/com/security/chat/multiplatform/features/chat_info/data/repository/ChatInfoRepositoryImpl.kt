package com.security.chat.multiplatform.features.chat_info.data.repository

import com.security.chat.multiplatform.common.core.error.AppError
import com.security.chat.multiplatform.common.core.network.NetworkManager
import com.security.chat.multiplatform.common.core.network.NetworkManagerFactory
import com.security.chat.multiplatform.common.core.network.entity.NetworkConfig
import com.security.chat.multiplatform.common.log.Log
import com.security.chat.multiplatform.features.add_chat.data.common.AddChatDataHelper
import com.security.chat.multiplatform.features.chat_info.data.entity.AddGroupChatParticipantsRequest
import com.security.chat.multiplatform.features.chat_info.data.entity.CreateGroupChatResponse
import com.security.chat.multiplatform.features.chat_info.data.entity.RemoveGroupChatParticipantRequest
import com.security.chat.multiplatform.features.chat_info.data.mapper.toData
import com.security.chat.multiplatform.features.chat_info.domain.entity.ChatInfo
import com.security.chat.multiplatform.features.chat_info.domain.entity.ChatMember
import com.security.chat.multiplatform.features.chat_info.domain.repository.ChatInfoRepository
import com.security.chat.multiplatform.features.chats.data.common.ChatsDataHelper
import com.security.chat.multiplatform.features.user.data.storage.UserStorage
import com.security.chat.multiplatform.features.users.data.common.UsersDataHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal class ChatInfoRepositoryImpl(
    private val addChatDataHelper: AddChatDataHelper,
    private val chatsDataHelper: ChatsDataHelper,
    private val usersDataHelper: UsersDataHelper,
    private val networkManagerFactory: NetworkManagerFactory,
    private val networkConfig: NetworkConfig,
    private val userStorage: UserStorage,
) : ChatInfoRepository {

    private val networkManager: NetworkManager by lazy {
        networkManagerFactory.build(
            baseUrl = "${networkConfig.host}:${networkConfig.port}",
            needAuthorization = true,
        )
    }

    override suspend fun getCurrentMembersFlow(chatId: String): Flow<List<ChatMember>> {
        return getChatInfoFlow(chatId).map { it?.members.orEmpty() }
    }

    override suspend fun searchMember(username: String): ChatMember {
        return addChatDataHelper
            .findUser(username)
            .let {
                ChatMember(
                    id = it.userId,
                    username = it.login,
                )
            }
    }

    override suspend fun fetchChatInfo(chatId: String) {
        chatsDataHelper.fetchChatInfo(chatId)
    }

    override suspend fun addMembers(
        chatId: String,
        memberIds: List<String>,
    ) {
        chatsDataHelper.updateChatInfo {
            val result: CreateGroupChatResponse = networkManager.runPost(
                relativePath = "/chats/participants",
                request = AddGroupChatParticipantsRequest(
                    chatId = chatId,
                    participantIds = memberIds,
                ),
            )
            result.toData()
        }
    }

    override fun getChatInfoFlow(chatId: String): Flow<ChatInfo?> {
        return chatsDataHelper.getChatInfoFlow(chatId)
            .distinctUntilChanged()
            .map { chat ->
                if (chat == null) return@map null
                val members = if (chat.isReadOnly) {
                    emptyList()
                } else {
                    (listOf(chat.authorId) + chat.participantIds).distinct().map { id ->
                        val username = try {
                            usersDataHelper.getOrFetchUser(id).username
                        } catch (error: AppError) {
                            Log.e(error, "Could not resolve a chat member name")
                            id
                        }
                        ChatMember(id = id, username = username)
                    }
                }
                ChatInfo(
                    authorId = chat.authorId,
                    members = members,
                    canManageMembers = !chat.isReadOnly && userStorage.getUserId() == chat.authorId,
                    isReadOnly = chat.isReadOnly,
                )
            }
    }

    override suspend fun removeMember(chatId: String, memberId: String) {
        chatsDataHelper.updateChatInfo {
            val result: CreateGroupChatResponse = networkManager.runPost(
                relativePath = "/chats/participants/remove",
                request = RemoveGroupChatParticipantRequest(
                    chatId = chatId,
                    participantId = memberId,
                ),
            )
            result.toData()
        }
    }
}

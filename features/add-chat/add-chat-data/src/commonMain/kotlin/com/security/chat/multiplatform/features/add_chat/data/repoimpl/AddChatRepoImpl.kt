package com.security.chat.multiplatform.features.add_chat.data.repoimpl

import com.security.chat.multiplatform.common.core.network.NetworkManager
import com.security.chat.multiplatform.common.core.network.NetworkManagerFactory
import com.security.chat.multiplatform.common.core.network.entity.NetworkConfig
import com.security.chat.multiplatform.features.add_chat.data.common.AddChatDataHelper
import com.security.chat.multiplatform.features.add_chat.data.entity.CreateChatRequest
import com.security.chat.multiplatform.features.add_chat.data.entity.CreateChatResponse
import com.security.chat.multiplatform.features.add_chat.data.entity.CreateGroupChatRequest
import com.security.chat.multiplatform.features.add_chat.data.entity.CreateGroupChatResponse
import com.security.chat.multiplatform.features.add_chat.domain.entity.CreateChatResult
import com.security.chat.multiplatform.features.add_chat.domain.entity.FindUserResult
import com.security.chat.multiplatform.features.add_chat.domain.repo.AddChatRepo
import com.security.chat.multiplatform.features.chats.data.common.ChatsDataHelper
import com.security.chat.multiplatform.features.chats.data.storage.ChatsStorage
import com.security.chat.multiplatform.features.chats.data.storage.entity.ChatSM
import com.security.chat.multiplatform.features.user.data.storage.UserStorage

internal class AddChatRepoImpl(
    private val networkManagerFactory: NetworkManagerFactory,
    private val networkConfig: NetworkConfig,
    private val userStorage: UserStorage,
    private val chatsStorage: ChatsStorage,
    private val chatsDataHelper: ChatsDataHelper,
    private val addChatDataHelper: AddChatDataHelper,
) : AddChatRepo {

    private val networkManager: NetworkManager by lazy {
        networkManagerFactory.build(
            baseUrl = "${networkConfig.host}:${networkConfig.port}",
            needAuthorization = true,
        )
    }

    override suspend fun findUser(username: String): FindUserResult {
        return addChatDataHelper
            .findUser(username = username)
            .let {
                FindUserResult(
                    userId = it.userId,
                    login = it.login,
                )
            }
    }

    override suspend fun createPersonalChat(secondUserId: String): CreateChatResult.PersonalChatCreated {
        val firstUserId = userStorage.getUserId() ?: error("user id not found")

        val result: CreateChatResponse = networkManager.runPost(
            relativePath = "/chats",
            request = CreateChatRequest(
                firstUserId = firstUserId,
                secondUserId = secondUserId,
            ),
        )

        return CreateChatResult.PersonalChatCreated(
            id = result.chatId,
        )
    }

    override suspend fun getUserId(): String {
        return checkNotNull(userStorage.getUserId())
    }

    override suspend fun createGroupChat(members: List<String>): CreateChatResult.GroupChatCreated {
        val response: CreateGroupChatResponse = networkManager.runPost(
            relativePath = "/group-chats",
            request = CreateGroupChatRequest(
                participantIds = members,
            ),
        )

        chatsStorage.saveChat(
            ChatSM.GroupChat(
                id = response.chatId,
                authorId = response.authorId,
                members = response.participantIds,
                isReadOnly = false,
                membershipVersion = 0L,
            ),
        )

        return CreateChatResult.GroupChatCreated(
            id = response.chatId,
        )
    }

    override suspend fun refreshChatsList() {
        chatsDataHelper.refreshChats()
    }
}

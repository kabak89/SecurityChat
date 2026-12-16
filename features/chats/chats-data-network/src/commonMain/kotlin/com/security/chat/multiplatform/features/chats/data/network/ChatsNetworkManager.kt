package com.security.chat.multiplatform.features.chats.data.network

import com.security.chat.multiplatform.common.core.network.LiveEventsManager
import com.security.chat.multiplatform.common.core.network.NetworkManager
import com.security.chat.multiplatform.common.core.network.NetworkManagerFactory
import com.security.chat.multiplatform.common.core.network.entity.NetworkConfig
import com.security.chat.multiplatform.features.chats.data.network.entity.ChatInfoNM
import com.security.chat.multiplatform.features.chats.data.network.entity.UserChatsNM
import kotlinx.coroutines.flow.Flow

public interface ChatsNetworkManager {
    public suspend fun getChats(): UserChatsNM
    public fun membershipChanges(): Flow<Boolean>
    public suspend fun getChatInfo(chatId: String): ChatInfoNM
}

internal class ChatsNetworkManagerImpl(
    private val networkManagerFactory: NetworkManagerFactory,
    private val networkConfig: NetworkConfig,
    private val liveEventsManager: LiveEventsManager,
) : ChatsNetworkManager {

    private val networkManager: NetworkManager by lazy {
        networkManagerFactory.build(
            baseUrl = "${networkConfig.host}:${networkConfig.port}",
            needAuthorization = true,
        )
    }

    override suspend fun getChats(): UserChatsNM = networkManager.runGet(relativePath = "/chats")

    override fun membershipChanges(): Flow<Boolean> {
        return liveEventsManager.subscribe<Boolean, Unit>(
            subscribeMessage = Unit,
            type = "chat.members.changed",
        )
    }

    override suspend fun getChatInfo(chatId: String): ChatInfoNM =
        networkManager.runGet(
            relativePath = "/chats/info",
            request = mapOf("id" to chatId),
        )
}

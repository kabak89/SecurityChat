package com.security.chat.multiplatform.features.mesh.data

import com.security.chat.multiplatform.common.core.network.NetworkManagerFactory
import com.security.chat.multiplatform.common.core.network.entity.NetworkConfig

internal class MeshRelayApi(
    networkManagerFactory: NetworkManagerFactory,
    networkConfig: NetworkConfig,
) {

    private val networkManager by lazy {
        networkManagerFactory.build(
            baseUrl = "${networkConfig.host}:${networkConfig.port}",
            needAuthorization = true,
        )
    }

    suspend fun upload(packet: SignedMeshData, isComment: Boolean): SignedMeshData {
        val path = if (isComment) "/messages/relay/comment" else "/messages/relay"
        return networkManager.runPost(relativePath = path, request = packet)
    }

    suspend fun getReceiptKey(): String {
        return networkManager.runGet<MeshReceiptKey>(relativePath = "/messages/relay/key").publicKey
    }
}

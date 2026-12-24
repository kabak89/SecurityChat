package com.security.chat.multiplatform.features.chat.data.network

import com.security.chat.multiplatform.common.core.network.LiveEventsManager
import com.security.chat.multiplatform.common.core.network.NetworkManager
import com.security.chat.multiplatform.common.core.network.NetworkManagerFactory
import com.security.chat.multiplatform.common.core.network.entity.NetworkConfig
import com.security.chat.multiplatform.common.core.network.entity.SocketEvent
import com.security.chat.multiplatform.features.chat.data.network.entity.ChatEventNM
import com.security.chat.multiplatform.features.chat.data.network.entity.ChatMessageNM
import com.security.chat.multiplatform.features.chat.data.network.entity.network.BaseMessageRequest
import com.security.chat.multiplatform.features.chat.data.network.entity.network.ChatEventAcknowledgement
import com.security.chat.multiplatform.features.chat.data.network.entity.network.ChatEventAcknowledgementRequest
import com.security.chat.multiplatform.features.chat.data.network.entity.network.ChatEventEnvelope
import com.security.chat.multiplatform.features.chat.data.network.entity.network.ChatEventError
import com.security.chat.multiplatform.features.chat.data.network.entity.network.ChatEventPublishRequest
import com.security.chat.multiplatform.features.chat.data.network.entity.network.ChatEventsSubscribeMessage
import com.security.chat.multiplatform.features.chat.data.network.entity.network.ChatMessage
import com.security.chat.multiplatform.features.chat.data.network.entity.network.ChatSubscribeMessage
import com.security.chat.multiplatform.features.chat.data.network.entity.network.GetMessagesResponse
import com.security.chat.multiplatform.features.chat.data.network.entity.network.ImageMessageRequest
import com.security.chat.multiplatform.features.chat.data.network.entity.network.MESSAGE_DELETED_EVENT_TYPE
import com.security.chat.multiplatform.features.chat.data.network.entity.network.MESSAGE_READ_EVENT_TYPE
import com.security.chat.multiplatform.features.chat.data.network.entity.network.MESSAGE_RECEIVED_EVENT_TYPE
import com.security.chat.multiplatform.features.chat.data.network.entity.network.MessageDeleteRequest
import com.security.chat.multiplatform.features.chat.data.network.entity.network.MessageReadEventPayload
import com.security.chat.multiplatform.features.chat.data.network.entity.network.MessageReceivedEventPayload
import com.security.chat.multiplatform.features.chat.data.network.entity.network.MessagesReceivedRequest
import com.security.chat.multiplatform.features.chat.data.network.entity.network.SendMessageRequest
import com.security.chat.multiplatform.features.chat.data.network.entity.network.SendMessageResponse
import com.security.chat.multiplatform.features.chat.data.network.entity.network.TextMessageRequest
import com.security.chat.multiplatform.features.chat.data.network.mapper.toChatEventNM
import com.security.chat.multiplatform.features.chat.data.network.mapper.toNM
import io.ktor.client.call.body
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlin.time.Duration.Companion.seconds

public interface ChatNetworkManager {
    public suspend fun getPendingSource(chatId: String, messageId: String): ChatMessageNM?
    public suspend fun getMessages(
        chatId: String,
        sourceMessageId: String? = null,
    ): List<ChatMessageNM>

    public suspend fun getNewMessagesFlow(
        chatId: String,
        authorId: String,
        deviceId: String,
        sourceMessageId: String? = null,
    ): Flow<ChatMessageNM>

    public suspend fun processNewMessages(serializedMessages: String): List<ChatMessageNM>

    public fun getEventsFlow(chatId: String, sourceMessageId: String? = null): Flow<ChatEventNM>
    public suspend fun acknowledgeEvent(event: ChatEventNM)
    public suspend fun publishMessageReceivedEvent(
        eventId: String,
        messageId: String,
        chatId: String,
        recipientUserId: String,
        receivedByUserId: String,
    )

    public suspend fun publishMessageReadEvent(
        eventId: String,
        messageId: String,
        chatId: String,
        recipientUserId: String,
        readByUserId: String,
    )

    public suspend fun confirmReceivingMessages(
        chatId: String,
        deviceId: String,
        messageIds: List<String>,
    )

    public suspend fun downloadFile(fileId: String, destinationPath: String)

    public suspend fun deleteMessage(chatId: String, messageId: String)

    public suspend fun uploadFile(fileId: String, path: String)

    public suspend fun sendMessage(message: BaseMessageRequest): List<String>?
}

internal class ChatNetworkManagerImpl(
    private val networkManagerFactory: NetworkManagerFactory,
    private val networkConfig: NetworkConfig,
    private val liveEventsManager: LiveEventsManager,
    private val json: Json,
) : ChatNetworkManager {

    private val networkManager: NetworkManager by lazy {
        networkManagerFactory.build(
            baseUrl = "${networkConfig.host}:${networkConfig.port}",
            needAuthorization = true,
        )
    }

    override suspend fun getMessages(
        chatId: String,
        sourceMessageId: String?,
    ): List<ChatMessageNM> {
        return networkManager.runGet<GetMessagesResponse>(
            relativePath = "/messages",
            request = buildMap {
                put("chat-id", chatId)
                if (sourceMessageId == null) {
                    put("include-comments", "true")
                } else {
                    put("source-message-id", sourceMessageId)
                }
            },
        )
            .messages
            .mapNotNull { it.toNM(json = json) }
            .filter { sourceMessageId == null || it.sourceMessageId == sourceMessageId }
    }

    override suspend fun getNewMessagesFlow(
        chatId: String,
        authorId: String,
        deviceId: String,
        sourceMessageId: String?,
    ): Flow<ChatMessageNM> {
        val subscribeMessage = ChatSubscribeMessage(
            sourceMessageId = sourceMessageId,
            includeComments = sourceMessageId == null,
            chatId = chatId,
            authorId = authorId,
            deviceId = deviceId,
        )

        return liveEventsManager
            .subscribe<ChatMessage, ChatSubscribeMessage>(
                subscribeMessage = subscribeMessage,
                type = "chat_message",
            )
            .mapNotNull { it.toNM(json = json) }
            .filter { sourceMessageId == null || it.sourceMessageId == sourceMessageId }
    }

    override suspend fun processNewMessages(serializedMessages: String): List<ChatMessageNM> {
        return json.decodeFromString<GetMessagesResponse>(serializedMessages).messages
            .mapNotNull { it.toNM(json = json) }
    }

    override fun getEventsFlow(chatId: String, sourceMessageId: String?): Flow<ChatEventNM> {
        return liveEventsManager
            .subscribeEvents<JsonElement, ChatEventsSubscribeMessage>(
                subscribeMessage = ChatEventsSubscribeMessage(
                    scope = "chat",
                    chatId = chatId,
                    sourceMessageId = sourceMessageId,
                    includeComments = sourceMessageId == null,
                ),
                type = "events",
            )
            .mapNotNull { event ->
                when (event) {
                    SocketEvent.Disconnected -> null
                    is SocketEvent.Message -> event.value.toChatEventNM(
                        connectionId = event.connectionId,
                        json = json,
                        chatId = chatId,
                    )
                }
            }
    }

    override suspend fun acknowledgeEvent(event: ChatEventNM) {
        val type = when (event) {
            is ChatEventNM.MessageDeleted -> MESSAGE_DELETED_EVENT_TYPE
            is ChatEventNM.MessageReceived -> MESSAGE_RECEIVED_EVENT_TYPE
            is ChatEventNM.MessageRead -> MESSAGE_READ_EVENT_TYPE
        }
        liveEventsManager.send(
            message = ChatEventAcknowledgementRequest(eventId = event.id, eventType = type),
            type = "event.ack",
            connectionId = event.connectionId,
        )
    }

    override suspend fun confirmReceivingMessages(
        chatId: String,
        deviceId: String,
        messageIds: List<String>,
    ) {
        networkManager.runPost<MessagesReceivedRequest, Unit>(
            relativePath = "/messages/received",
            request = MessagesReceivedRequest(
                chatId = chatId,
                messageIds = messageIds,
                deviceId = deviceId,
            ),
        )
    }

    override suspend fun publishMessageReceivedEvent(
        eventId: String,
        messageId: String,
        chatId: String,
        recipientUserId: String,
        receivedByUserId: String,
    ) {
        val request = ChatEventPublishRequest(
            recipientUserId = recipientUserId,
            chatId = chatId,
            event = ChatEventEnvelope(
                id = eventId,
                type = MESSAGE_RECEIVED_EVENT_TYPE,
                payload = json.encodeToString(
                    MessageReceivedEventPayload(
                        messageId = messageId,
                        chatId = chatId,
                        receivedByUserId = receivedByUserId,
                    ),
                ),
            ),
        )
        publishEvent(request)
    }

    override suspend fun publishMessageReadEvent(
        eventId: String,
        messageId: String,
        chatId: String,
        recipientUserId: String,
        readByUserId: String,
    ) {
        val request = ChatEventPublishRequest(
            recipientUserId = recipientUserId,
            chatId = chatId,
            event = ChatEventEnvelope(
                id = eventId,
                type = MESSAGE_READ_EVENT_TYPE,
                payload = json.encodeToString(
                    MessageReadEventPayload(
                        messageId = messageId,
                        chatId = chatId,
                        readByUserId = readByUserId,
                    ),
                ),
            ),
        )
        publishEvent(request)
    }

    override suspend fun downloadFile(fileId: String, destinationPath: String) {
        networkManager.runGetFile(
            relativePath = "/files/$fileId",
            destinationPath = destinationPath,
        )
    }

    override suspend fun deleteMessage(chatId: String, messageId: String) {
        val response = withTimeoutOrNull(15.seconds) {
            liveEventsManager.subscribe<ChatEventEnvelope, MessageDeleteRequest>(
                subscribeMessage = MessageDeleteRequest(chatId = chatId, messageId = messageId),
                type = "message.delete",
            )
                .onEach { envelope ->
                    if (envelope.type == "events.error") {
                        val eventError = json.decodeFromString<ChatEventError>(envelope.payload)
                        error("Message deletion failed: ${eventError.code}: ${eventError.message}")
                    }
                }
                .first { it.type == "events.published" }
        }
        checkNotNull(response) { "Timed out deleting message: id=$messageId" }
    }

    override suspend fun uploadFile(fileId: String, path: String) {
        networkManager.runPostFile(relativePath = "/files/$fileId", filePath = path)
    }

    override suspend fun sendMessage(message: BaseMessageRequest): List<String>? {
        val request = when (message) {
            is TextMessageRequest -> SendMessageRequest(
                type = if (message.sourceMessageId == null) "text" else "comment",
                message = json.encodeToString(message),
            )

            is ImageMessageRequest -> SendMessageRequest(
                type = "image",
                message = json.encodeToString(message),
            )
        }
        val response = networkManager.runPost<SendMessageRequest, HttpResponse>(
            relativePath = "/messages",
            request = request,
        )
        if (response.contentType()?.match(ContentType.Application.Json) == true) {
            return response.body<SendMessageResponse>().acceptedRecipientIds
        }
        if (message.replyToMessageId != null) {
            /** Older servers confirm with plain text. Keep the recipients sent by this client. */
            return message.recipients.map { it.recipientId }
        }
        return null
    }

    override suspend fun getPendingSource(chatId: String, messageId: String): ChatMessageNM? {
        return networkManager.runGet<GetMessagesResponse>(
            relativePath = "/messages",
            request = mapOf("chat-id" to chatId, "message-id" to messageId),
        ).messages.mapNotNull { it.toNM(json) }
            .firstOrNull { it.id == messageId && it.sourceMessageId == null }
    }

    private suspend fun publishEvent(request: ChatEventPublishRequest) {
        val eventId = requireNotNull(request.event.id)
        val acknowledgement = withTimeoutOrNull(15.seconds) {
            liveEventsManager.subscribe<ChatEventEnvelope, ChatEventPublishRequest>(
                subscribeMessage = request,
                type = "event.publish",
            )
                .onEach { response ->
                    if (response.type == "events.error") {
                        val eventError = json.decodeFromString<ChatEventError>(response.payload)
                        error("Event publication failed: ${eventError.code}: ${eventError.message}")
                    }
                }
                .first { response ->
                    response.type == "events.published" &&
                            json.decodeFromString<ChatEventAcknowledgement>(response.payload)
                                .eventId == eventId
                }
        }
        checkNotNull(acknowledgement) {
            "Timed out publishing ${request.event.type} event: id=$eventId"
        }
    }
}

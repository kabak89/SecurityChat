package com.security.chat.multiplatform.features.chat.data.common

import com.github.michaelbull.result.coroutines.runSuspendCatching
import com.github.michaelbull.result.getOrElse
import com.github.michaelbull.result.getOrThrow
import com.github.michaelbull.result.onErr
import com.security.chat.multiplatform.common.core.files.FileManager
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.log.Log
import com.security.chat.multiplatform.features.chat.data.common.mapper.toSM
import com.security.chat.multiplatform.features.chat.data.network.ChatNetworkManager
import com.security.chat.multiplatform.features.chat.data.network.entity.ChatMessageNM
import com.security.chat.multiplatform.features.chat.data.storage.ChatStorage
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageRecipientSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.MessageSM
import com.security.chat.multiplatform.features.chat.data.storage.entity.Status
import com.security.chat.multiplatform.features.chats.data.network.ChatsNetworkManager
import com.security.chat.multiplatform.features.chats.data.storage.ChatsStorage
import com.security.chat.multiplatform.features.chats.data.storage.entity.ChatSM
import com.security.chat.multiplatform.features.user.data.storage.UserStorage
import dev.whyoleg.cryptography.CryptographyProvider
import dev.whyoleg.cryptography.algorithms.AES
import dev.whyoleg.cryptography.algorithms.RSA
import dev.whyoleg.cryptography.algorithms.SHA512
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import org.jetbrains.compose.resources.getString
import securitychat.common.localization.generated.resources.push_stub_image
import kotlin.io.encoding.Base64

public interface ChatDataHelper {
    /** TODO: Remove this method once the legacy message status migration is no longer needed. */
    public suspend fun migrateMessageStatuses()
    public suspend fun restoreOutgoingMessageRecipients(chatId: String)
    public suspend fun fetchAndSaveMessages(chatId: String, sourceMessageId: String? = null)

    /** Saves the push payload and returns all unread incoming message previews for the chat. */
    public suspend fun processPushPayload(
        serializedMessages: String,
        chatId: String,
        sourceMessageId: String? = null,
    ): List<String>

    public suspend fun processNewMessage(
        message: ChatMessageNM,
        chatId: String,
    )

    public suspend fun decryptText(
        text: String,
        privateKeyString: String,
        key: String,
    ): String

    public suspend fun decryptKey(
        key: String,
        privateKeyString: String,
    ): String

    public suspend fun encryptText(
        text: String,
        key: String,
    ): String

    public suspend fun encryptFile(
        sourcePath: String,
        destinationPath: String,
        key: String,
    )

    public suspend fun decryptFile(
        sourcePath: String,
        destinationPath: String,
        key: String,
    )

    public suspend fun encryptKey(
        key: String,
        publicKeyString: String,
    ): String

    public suspend fun getOneTimeEncryptionKey(): String

    public suspend fun deleteMessage(chatId: String, messageId: String, deletedByUserId: String)
    public suspend fun discardUnsent(userId: String, chatIds: Set<String>)
    public suspend fun deleteImageFiles(fileId: String)
}

public fun interface ThreadCleanup {
    public suspend fun remove(chatId: String, sourceMessageId: String)
}

internal class ChatDataHelperImpl(
    private val threadCleanup: ThreadCleanup,
    private val notifier: IncomingMessageNotifier,
    private val userStorage: UserStorage,
    private val chatNetworkManager: ChatNetworkManager,
    private val chatStorage: ChatStorage,
    private val fileManager: FileManager,
    private val dispatcherProvider: DispatcherProviderInterface,
    private val chatEventsPublisher: ChatEventsPublisher,
    private val chatsStorage: ChatsStorage,
    private val chatsNetworkManager: ChatsNetworkManager,
) : ChatDataHelper {

    private val downloadLocks: MutableMap<String, DownloadLock> = mutableMapOf()
    private val downloadLocksGuard: Mutex = Mutex()

    override suspend fun migrateMessageStatuses() {
        val userId = checkNotNull(userStorage.getUserId())
        chatStorage.migrateMessageStatuses(userId = userId)
    }

    override suspend fun restoreOutgoingMessageRecipients(chatId: String) {
        val userId = checkNotNull(userStorage.getUserId())
        chatStorage.restoreOutgoingMessageRecipients(
            chatId = chatId,
            authorId = userId,
            recipientUserIds = getOtherParticipantIds(chatId = chatId, userId = userId),
        )
    }

    override suspend fun fetchAndSaveMessages(chatId: String, sourceMessageId: String?) {
        val messages = chatNetworkManager.getMessages(chatId, sourceMessageId)
        saveAndConfirmReceivingOfMessages(messages = messages, chatId = chatId)
        if (sourceMessageId != null) fetchMissingSource(chatId, sourceMessageId)
    }

    override suspend fun processPushPayload(
        serializedMessages: String,
        chatId: String,
        sourceMessageId: String?,
    ): List<String> {
        migrateMessageStatuses()
        val messages = chatNetworkManager.processNewMessages(serializedMessages)
        val saved = saveAndConfirmReceivingOfMessages(
            messages = messages,
            chatId = chatId,
            fromPush = true,
        )
        val userId = checkNotNull(userStorage.getUserId())
        if (sourceMessageId != null) fetchMissingSource(chatId, sourceMessageId)
        if (saved.none { it.authorId != userId && it.sourceMessageId == sourceMessageId }) return emptyList()
        val unreadMessages = chatStorage.getUnreadMessages(
            sourceMessageId = sourceMessageId,
            chatId = chatId,
            userId = userId,
        )

        return unreadMessages.map { message ->
            when (message) {
                is MessageSM.Text -> message.text
                is MessageSM.Image -> getString(StringRes.push_stub_image)
            }
        }
    }

    override suspend fun processNewMessage(
        message: ChatMessageNM,
        chatId: String,
    ) {
        saveAndConfirmReceivingOfMessages(messages = listOf(message), chatId = chatId)
    }

    override suspend fun decryptText(
        text: String,
        privateKeyString: String,
        key: String,
    ): String {
        return withContext(dispatcherProvider.Default) {
            val rawAesKey = Base64.decode(
                decryptKey(key = key, privateKeyString = privateKeyString),
            )

            val aesGcm = CryptographyProvider.Default.get(AES.GCM)
            val aesKey = aesGcm.keyDecoder().decodeFromByteArray(
                format = AES.Key.Format.RAW,
                bytes = rawAesKey,
            )

            val ciphertextBytes = Base64.decode(text)

            return@withContext runSuspendCatching {
                aesKey.cipher().decrypt(ciphertext = ciphertextBytes).decodeToString()
            }
                .onErr {
                    Log.e(
                        "AES-GCM decrypt failed: aesKeyBytes=${rawAesKey.size}, " +
                                "ciphertextBytes=${ciphertextBytes.size}, " +
                                "wrappedKeyBytes=${Base64.decode(key).size}",
                    )
                }
                .getOrThrow()
        }
    }

    override suspend fun decryptKey(
        key: String,
        privateKeyString: String,
    ): String {
        return withContext(dispatcherProvider.Default) {
            val rsa = CryptographyProvider.Default.get(RSA.OAEP)
            val privateKeyBytes = Base64.decode(privateKeyString)
            val privateKey = rsa.privateKeyDecoder(digest = SHA512).decodeFromByteArray(
                format = RSA.PrivateKey.Format.DER,
                bytes = privateKeyBytes,
            )

            val encryptedAesKeyBytes = Base64.decode(key)
            val rawAesKey = privateKey.decryptor().decrypt(encryptedAesKeyBytes)

            Base64.encode(rawAesKey)
        }
    }

    override suspend fun encryptText(
        text: String,
        key: String,
    ): String {
        return withContext(dispatcherProvider.Default) {
            val rawAesKey = Base64.decode(key)
            val aesGcm = CryptographyProvider.Default.get(AES.GCM)

            val aesKey = aesGcm.keyDecoder().decodeFromByteArray(
                format = AES.Key.Format.RAW,
                bytes = rawAesKey,
            )

            val encryptedTextBytes = aesKey.cipher().encrypt(plaintext = text.encodeToByteArray())
            Base64.encode(encryptedTextBytes)
        }
    }

    override suspend fun encryptFile(
        sourcePath: String,
        destinationPath: String,
        key: String,
    ) {
        withContext(dispatcherProvider.IO) {
            val provider = CryptographyProvider.Default
            val rawAesKey = Base64.decode(key)
            val aesGcm = provider.get(AES.GCM)
            val aesKey = aesGcm.keyDecoder().decodeFromByteArray(
                format = AES.Key.Format.RAW,
                bytes = rawAesKey,
            )
            val cipher = aesKey.cipher()

            SystemFileSystem.source(Path(sourcePath)).use { fileSource ->
                val encryptingSource = cipher.encryptingSource(fileSource)
                SystemFileSystem.sink(Path(destinationPath)).buffered().use { out ->
                    encryptingSource.buffered().transferTo(out)
                }
            }
        }
    }

    override suspend fun decryptFile(
        sourcePath: String,
        destinationPath: String,
        key: String,
    ) {
        withContext(dispatcherProvider.IO) {
            val provider = CryptographyProvider.Default
            val rawAesKey = Base64.decode(key)
            val aesGcm = provider.get(AES.GCM)
            val aesKey = aesGcm.keyDecoder().decodeFromByteArray(
                format = AES.Key.Format.RAW,
                bytes = rawAesKey,
            )
            val cipher = aesKey.cipher()

            SystemFileSystem.source(Path(sourcePath)).use { fileSource ->
                val decryptingSource = cipher.decryptingSource(fileSource)
                SystemFileSystem.sink(Path(destinationPath)).buffered().use { out ->
                    decryptingSource.buffered().transferTo(out)
                }
            }
        }
    }

    override suspend fun encryptKey(
        key: String,
        publicKeyString: String,
    ): String {
        return withContext(dispatcherProvider.Default) {
            val provider = CryptographyProvider.Default
            val rsa = provider.get(RSA.OAEP)
            val publicKey = rsa.publicKeyDecoder(digest = SHA512).decodeFromByteArray(
                format = RSA.PublicKey.Format.DER,
                bytes = Base64.decode(publicKeyString),
            )
            val encryptedKeyBytes = publicKey.encryptor().encrypt(Base64.decode(key))
            Base64.encode(encryptedKeyBytes)
        }
    }

    override suspend fun getOneTimeEncryptionKey(): String {
        return withContext(dispatcherProvider.Default) {
            val aesGcm = CryptographyProvider.Default.get(AES.GCM)
            val aesKey = aesGcm.keyGenerator(AES.Key.Size.B256).generateKey()
            val rawAesKey = aesKey.encodeToByteArray(AES.Key.Format.RAW)
            Base64.encode(rawAesKey)
        }
    }

    override suspend fun deleteMessage(
        chatId: String,
        messageId: String,
        deletedByUserId: String,
    ) {
        /** Finish cache cleanup if the subscription is cancelled after the database commit. */
        withContext(NonCancellable) {
            val original = chatStorage.getMessage(chatId, messageId)
            val fileId = chatStorage.deleteMessage(
                chatId = chatId,
                messageId = messageId,
                deletedByUserId = deletedByUserId,
            )
            if (original != null && original.sourceMessageId == null && original.authorId == deletedByUserId) {
                threadCleanup.remove(chatId, messageId)
            }
            if (fileId != null) deleteImageFiles(fileId)
        }
    }

    override suspend fun discardUnsent(userId: String, chatIds: Set<String>) {
        withContext(NonCancellable) {
            chatStorage.discardUnsent(userId, chatIds).forEach { fileId ->
                deleteImageFiles(fileId)
            }
        }
    }

    override suspend fun deleteImageFiles(fileId: String) {
        withDownloadLock(fileId) {
            val imagesDirectory = fileManager.getImagesDirectoryPath()
            val encryptedDirectory =
                fileManager.getDataDirectoryPath(FileManager.ENCRYPTED_IMAGES_FOLDER)
            fileManager.deleteFile(path = "$imagesDirectory/$fileId")
            fileManager.deleteFile(path = "$encryptedDirectory/$fileId")
        }
    }

    private suspend fun saveAndConfirmReceivingOfMessages(
        messages: List<ChatMessageNM>,
        chatId: String,
        fromPush: Boolean = false,
    ): List<MessageSM> {
        if (messages.isEmpty() || chatsStorage.getChat(chatId)?.isReadOnly == true) return emptyList()

        migrateMessageStatuses()

        val privateKey = checkNotNull(userStorage.getKeys()?.privateKey)
        val userId = checkNotNull(userStorage.getUserId())
        val incomingRecipients = listOf(
            MessageRecipientSM(userId = userId, status = Status.ReceivedByReceiver),
        )
        val outgoingRecipients = if (messages.any { it.authorId == userId }) {
            getOtherParticipantIds(chatId = chatId, userId = userId).map { participantId ->
                MessageRecipientSM(userId = participantId, status = Status.Sent)
            }
        } else {
            emptyList()
        }

        val messagesToStore = messages.mapNotNull {
            if (chatStorage.isMessageDeleted(
                    chatId = chatId,
                    messageId = it.id,
                    authorId = it.authorId,
                )
            ) {
                return@mapNotNull null
            }
            it.toSMOrNull(
                chatId = chatId,
                privateKey = privateKey,
                recipients = if (it.authorId == userId) outgoingRecipients else incomingRecipients,
            )
        }

        /** A socket acknowledgement can remove the server's push payload. Notify before acknowledging. */
        val newMessages = withContext(NonCancellable) {
            val inserted =
                chatStorage.saveSyncedMessages(messages = messagesToStore, userId = userId)
            if (!fromPush) notifier.notifyInserted(inserted, userId)
            inserted
        }
        for (message in messagesToStore.filterIsInstance<MessageSM.Image>()) {
            if (chatStorage.isMessageDeleted(
                    chatId = chatId,
                    messageId = message.id,
                    authorId = message.authorId,
                )
            ) {
                deleteImageFiles(message.fileId)
            }
        }
        chatEventsPublisher.start(chatId)
        val messageIds = messagesToStore.map { it.id } + messages.filter {
            chatStorage.isMessageDeleted(chatId = chatId, messageId = it.id, authorId = it.authorId)
        }.map { it.id }

        confirmReceivingMessages(
            chatId = chatId,
            messageIds = messageIds,
        )

        return newMessages
    }

    private suspend fun getOtherParticipantIds(chatId: String, userId: String): List<String> {
        val chat = chatsStorage.getChat(chatId) ?: run {
            val response = chatsNetworkManager.getChatInfo(chatId)
            chatsStorage.saveChat(
                ChatSM.GroupChat(
                    id = response.id,
                    authorId = response.authorId,
                    members = response.participantIds,
                    isReadOnly = false,
                    membershipVersion = response.membershipVersion ?: 0L,
                ),
            )
            checkNotNull(chatsStorage.getChat(chatId))
        }
        return (chat.members + chat.authorId).distinct().filter { it != userId }
    }

    private suspend fun confirmReceivingMessages(
        chatId: String,
        messageIds: List<String>,
    ) {
        if (messageIds.isEmpty()) return
        val deviceId = requireNotNull(userStorage.getDeviceId())

        chatNetworkManager.confirmReceivingMessages(
            chatId = chatId,
            messageIds = messageIds,
            deviceId = deviceId,
        )
    }

    private suspend fun downloadImage(message: MessageSM.Image) {
        withDownloadLock(message.fileId) {
            val imagesDirectory = fileManager.getImagesDirectoryPath()
            val destinationPath = "$imagesDirectory/${message.fileId}"
            if (fileManager.fileExists(destinationPath)) return@withDownloadLock

            val stagingDirectory = fileManager.getCacheDirectoryPath(FileManager.DOWNLOADS_FOLDER)
            val encryptedPath = "$stagingDirectory/${message.fileId}$ENCRYPTED_SUFFIX"
            val decryptedPath = "$stagingDirectory/${message.fileId}"

            try {
                chatNetworkManager.downloadFile(
                    fileId = message.fileId,
                    destinationPath = encryptedPath,
                )

                decryptFile(
                    sourcePath = encryptedPath,
                    destinationPath = decryptedPath,
                    key = message.key,
                )

                fileManager.moveFile(
                    sourcePath = decryptedPath,
                    destinationPath = destinationPath,
                )
            } finally {
                fileManager.deleteFile(path = encryptedPath)
                fileManager.deleteFile(path = decryptedPath)
            }
        }
    }

    private suspend fun withDownloadLock(fileId: String, action: suspend () -> Unit) {
        val lock = downloadLocksGuard.withLock {
            downloadLocks.getOrPut(fileId) { DownloadLock() }.also { it.holderCount++ }
        }

        try {
            lock.mutex.withLock { action() }
        } finally {
            /** Releasing suspends, so cancellation would otherwise keep the entry forever. */
            withContext(NonCancellable) {
                downloadLocksGuard.withLock {
                    lock.holderCount--
                    if (lock.holderCount == 0) downloadLocks.remove(fileId)
                }
            }
        }
    }

    private suspend fun ChatMessageNM.toSMOrNull(
        chatId: String,
        privateKey: String,
        recipients: List<MessageRecipientSM>,
    ): MessageSM? {
        return runSuspendCatching {
            val message = toSM(
                chatId = chatId,
                decryptMessage = { encryptedText, key ->
                    decryptText(
                        text = encryptedText,
                        privateKeyString = privateKey,
                        key = key,
                    )
                },
                decryptKey = { key ->
                    decryptKey(key = key, privateKeyString = privateKey)
                },
                recipients = recipients,
            )
            when (message) {
                is MessageSM.Image -> {
                    downloadImage(message)
                    message.copy(isDownloaded = true)
                }

                is MessageSM.Text -> message
            }
        }
            .getOrElse { error ->
                val userId = userStorage.getUserId()

                val type = when (this) {
                    is ChatMessageNM.Text -> "text"
                    is ChatMessageNM.Image -> "image"
                }
                val message =
                    "Skipped $type message: id=$id, authorId=$authorId, timestamp=$timestamp. userId = $userId"

                Log.e(error, message)
                null
            }
    }

    private suspend fun fetchMissingSource(chatId: String, sourceMessageId: String) {
        if (chatStorage.getMessage(chatId, sourceMessageId) != null) return
        val source = chatNetworkManager.getPendingSource(chatId, sourceMessageId) ?: return
        saveAndConfirmReceivingOfMessages(messages = listOf(source), chatId = chatId)
    }

    private class DownloadLock {
        val mutex: Mutex = Mutex()
        var holderCount: Int = 0
    }
}

/** Keeps the still encrypted download apart from its decrypted result in the same directory. */
private const val ENCRYPTED_SUFFIX = ".encrypted"

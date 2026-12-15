package com.security.chat.multiplatform.features.chat.data.storage

import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.encryption.sha256Hash
import com.security.chat.multiplatform.common.log.Log
import com.security.chat.multiplatform.common.settings.EncryptedSettings
import com.security.chat.multiplatform.features.chat.data.storage.entity.ChatDraftSM
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64

public interface ChatDraftStorage {
    public suspend fun getDraft(userId: String, chatId: String): ChatDraftSM?
    public suspend fun saveDraft(userId: String, chatId: String, draft: ChatDraftSM?)
    public suspend fun clearAll()
}

internal class ChatDraftStorageImpl(
    private val settings: EncryptedSettings,
    private val dispatcherProvider: DispatcherProviderInterface,
) : ChatDraftStorage {

    private val mutex = Mutex()

    override suspend fun getDraft(userId: String, chatId: String): ChatDraftSM? {
        return withContext(dispatcherProvider.IO) {
            mutex.withLock {
                val key = draftKey(userId, chatId)
                val json = readJson(key) ?: return@withLock null
                try {
                    Json.decodeFromString<ChatDraftSM>(json)
                } catch (_: SerializationException) {
                    Log.e("Invalid chat draft in encrypted settings")
                    deleteDraft(key)
                    null
                }
            }
        }
    }

    override suspend fun saveDraft(userId: String, chatId: String, draft: ChatDraftSM?) {
        withContext(dispatcherProvider.IO) {
            mutex.withLock {
                val key = draftKey(userId, chatId)
                if (draft == null) {
                    deleteDraft(key)
                } else {
                    val keys = draftKeys()
                    if (key !in keys) {
                        writeJson(INDEX, Json.encodeToString(keys + key))
                    }
                    writeJson(key, Json.encodeToString(draft))
                }
            }
        }
    }

    override suspend fun clearAll() {
        withContext(dispatcherProvider.IO) {
            mutex.withLock {
                draftKeys().forEach { writeJson(it, null) }
                writeJson(INDEX, null)
            }
        }
    }

    private fun draftKey(userId: String, chatId: String): String {
        return "draft_" + sha256Hash("${userId.length}:$userId$chatId")
    }

    private fun draftKeys(): Set<String> {
        val index = readJson(INDEX) ?: return emptySet()
        return try {
            Json.decodeFromString<Set<String>>(index)
        } catch (_: SerializationException) {
            Log.e("Invalid chat draft index in encrypted settings")
            emptySet()
        }
    }

    private fun deleteDraft(key: String) {
        writeJson(key, null)
        val remaining = draftKeys() - key
        writeJson(INDEX, if (remaining.isEmpty()) null else Json.encodeToString(remaining))
    }

    /** Large drafts and indexes exceed the encrypted Java Preferences value limit. */
    private fun readJson(key: String): String? {
        val value = settings.getString(key) ?: return null
        val count = value.toIntOrNull() ?: return value
        val encoded = buildString {
            repeat(count) { part ->
                val chunk = settings.getString("$key.$part")
                if (chunk == null) {
                    Log.e("Missing part of encrypted chat draft data")
                    return null
                }
                append(chunk)
            }
        }
        return Base64.decode(encoded).decodeToString()
    }

    private fun writeJson(key: String, value: String?) {
        val previous = settings.getString(key)?.toIntOrNull() ?: 0
        val bytes = value?.encodeToByteArray()
        val parts = if (bytes != null && bytes.size > PART_SIZE) {
            Base64.encode(bytes).chunked(PART_SIZE)
        } else {
            emptyList()
        }
        parts.forEachIndexed { part, data -> settings.putString("$key.$part", data) }
        settings.putString(key, if (parts.isEmpty()) value else parts.size.toString())
        for (part in parts.size until previous) {
            settings.putString("$key.$part", null)
        }
    }
}

private const val INDEX = "KEY_CHAT_DRAFTS"
private const val PART_SIZE = 5_800

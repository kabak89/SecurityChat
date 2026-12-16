package com.security.chat.multiplatform.features.chats.data.storage

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.db.SqlSchema
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.security.chat.multiplatform.common.core.db.SecuredDatabaseDriverFactory
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.features.chats.data.storage.entity.ChatSM
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChatsStorageTest {
    @Test
    fun `single and full snapshots replace members without affecting other chats`() {
        runTest {
            withStorage { storage ->
                val chat = ChatSM.GroupChat(
                    id = "one",
                    authorId = "owner",
                    members = listOf("alice", "bob"),
                    isReadOnly = false,
                    membershipVersion = 0L,
                )
                val other = chat.copy(id = "two")
                storage.saveChats(chats = listOf(chat, other), removedChatIds = emptySet())
                val reduced = chat.copy(members = listOf("alice"))
                storage.saveChat(reduced)
                assertEquals(reduced, storage.getChat("one"))
                assertEquals(other, storage.getChat("two"))
                storage.saveChats(
                    chats = listOf(reduced.copy(members = emptyList())),
                    removedChatIds = emptySet(),
                )
                assertEquals(emptyList(), storage.getChat("one")?.members)
                assertNull(storage.getChat("two"))
            }
        }
    }

    @Test
    fun `only locally known removed groups stay readable and adding back restores access`() {
        runTest {
            withStorage { storage ->
                val chat = ChatSM.GroupChat(
                    id = "one",
                    authorId = "owner",
                    members = listOf("alice"),
                    isReadOnly = false,
                    membershipVersion = 0L,
                )
                storage.saveChat(chat)
                repeat(2) {
                    storage.saveChats(chats = emptyList(), removedChatIds = setOf("one", "absent"))
                    assertEquals(
                        listOf(chat.copy(isReadOnly = true)),
                        storage.getChatsFlow().first(),
                    )
                    assertEquals(chat.copy(isReadOnly = true), storage.getChatFlow("one").first())
                }
                storage.saveChats(chats = listOf(chat), removedChatIds = emptySet())
                assertEquals(chat, storage.getChat("one"))
                storage.clearAll()
                assertNull(storage.getChat("one"))
            }
        }
    }

    private suspend fun TestScope.withStorage(block: suspend (ChatsStorage) -> Unit) {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        try {
            ChatsDb.Schema.create(driver).await()
            val dispatcher = StandardTestDispatcher(testScheduler)
            val storage = ChatsStorageImpl(
                dispatcherProvider = object : DispatcherProviderInterface {
                    override val Default = dispatcher
                    override val IO = dispatcher
                    override val Unconfined = dispatcher
                    override val Main = Dispatchers.Main
                },
                driverFactory = object : SecuredDatabaseDriverFactory {
                    override fun createDriver(
                        databaseName: String,
                        sqlSchema: SqlSchema<QueryResult.AsyncValue<Unit>>,
                        version: Int,
                    ): SqlDriver = driver
                },
            )
            block(storage)
        } finally {
            driver.close()
        }
    }
}

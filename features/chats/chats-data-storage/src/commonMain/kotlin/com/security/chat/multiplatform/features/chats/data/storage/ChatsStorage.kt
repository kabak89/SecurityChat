package com.security.chat.multiplatform.features.chats.data.storage

import app.cash.sqldelight.coroutines.asFlow
import com.security.chat.multiplatform.common.core.db.DatabaseCreator
import com.security.chat.multiplatform.common.core.db.SecuredDatabaseDriverFactory
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.features.chats.data.storage.entity.ChatSM
import com.security.chat.multiplatform.features.chats.data.storage.mapper.toTable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

public interface ChatsStorage {
    public suspend fun saveChats(chats: List<ChatSM>, removedChatIds: Set<String>)
    public suspend fun getChat(id: String): ChatSM.GroupChat?
    public fun getChatFlow(id: String): Flow<ChatSM?>
    public fun getChatsFlow(): Flow<List<ChatSM>>
    public suspend fun clearAll()
    public suspend fun saveChat(chat: ChatSM)
    public suspend fun getActiveMembershipVersions(): Map<String, Long>
}

internal class ChatsStorageImpl(
    private val dispatcherProvider: DispatcherProviderInterface,
    private val driverFactory: SecuredDatabaseDriverFactory,
) : ChatsStorage {

    private val dbCreator: DatabaseCreator<ChatsDb> =
        DatabaseCreator(
            dispatcherProvider = dispatcherProvider,
            create = {
                ChatsDb(
                    driver = driverFactory.createDriver(
                        databaseName = "personal_chats.db",
                        sqlSchema = ChatsDb.Schema,
                        version = 5,
                    ),
                )
            },
        )

    override suspend fun saveChats(chats: List<ChatSM>, removedChatIds: Set<String>) {
        withContext(dispatcherProvider.IO) {
            val db = dbCreator.getDb()
            db.transaction {
                val archived = db.groupChatTableQueries.getAll().executeAsList()
                    .filter { it.id in removedChatIds }
                    .map { chat ->
                        ChatSM.GroupChat(
                            id = chat.id,
                            authorId = chat.authorId,
                            members = db.groupChatMemberTableQueries.getUserIdsByGroupChatId(chat.id)
                                .executeAsList(),
                            isReadOnly = true,
                            membershipVersion = chat.membershipVersion,
                        )
                    }
                db.personalChatTableQueries.removeAll()
                db.groupChatMemberTableQueries.removeAll()
                db.groupChatTableQueries.removeAll()
                archived.forEach { db.insertChat(it) }
                chats.forEach { db.insertChat(it) }
            }
        }
    }

    override suspend fun getChat(id: String): ChatSM.GroupChat? {
        return withContext(dispatcherProvider.IO) {
            val db = dbCreator.getDb()
            val groupChatTable =
                db.groupChatTableQueries.getById(id).executeAsOneOrNull() ?: return@withContext null

            val members = db.groupChatMemberTableQueries.getUserIdsByGroupChatId(groupChatTable.id)
                .executeAsList()

            ChatSM.GroupChat(
                id = groupChatTable.id,
                members = members,
                authorId = groupChatTable.authorId,
                isReadOnly = groupChatTable.isReadOnly != 0L,
                membershipVersion = groupChatTable.membershipVersion,
            )
        }
    }

    override fun getChatFlow(id: String): Flow<ChatSM?> {
        return dbCreator.dbFlow
            .flatMapLatest { db ->
                db.groupChatTableQueries.getById(id)
                    .asFlow()
                    .map { it.executeAsOneOrNull() }
                    .flatMapLatest { groupChatTable ->
                        if (groupChatTable == null) {
                            flowOf(null)
                        } else {
                            db.groupChatMemberTableQueries
                                .getUserIdsByGroupChatId(groupChatTable.id)
                                .asFlow()
                                .map { membersQuery ->
                                    ChatSM.GroupChat(
                                        id = groupChatTable.id,
                                        authorId = groupChatTable.authorId,
                                        isReadOnly = groupChatTable.isReadOnly != 0L,
                                        membershipVersion = groupChatTable.membershipVersion,
                                        members = membersQuery.executeAsList(),
                                    )
                                }
                        }
                    }
            }
            .flowOn(dispatcherProvider.IO)
    }

    override suspend fun clearAll() {
        withContext(dispatcherProvider.IO) {
            dbCreator.getDb().personalChatTableQueries.removeAll()
            dbCreator.getDb().groupChatMemberTableQueries.removeAll()
            dbCreator.getDb().groupChatTableQueries.removeAll()
        }
    }

    override suspend fun saveChat(chat: ChatSM) {
        withContext(dispatcherProvider.IO) {
            val db = dbCreator.getDb()

            db.transaction {
                db.groupChatMemberTableQueries.deleteByGroupChatId(chat.id)
                db.insertChat(chat)
            }
        }
    }

    override fun getChatsFlow(): Flow<List<ChatSM>> {
        return dbCreator.dbFlow
            .flatMapLatest { db ->
                db.groupChatTableQueries.getAll()
                    .asFlow()
                    .map { it.executeAsList() }
                    .flatMapLatest { groupChatIds ->
                        if (groupChatIds.isEmpty()) {
                            flowOf(emptyList())
                        } else {
                            val chatFlows: List<Flow<ChatSM.GroupChat>> =
                                groupChatIds.map { groupChatTable ->
                                    db.groupChatMemberTableQueries
                                        .getUserIdsByGroupChatId(groupChatTable.id)
                                        .asFlow()
                                        .map { membersQuery ->
                                            ChatSM.GroupChat(
                                                id = groupChatTable.id,
                                                authorId = groupChatTable.authorId,
                                                isReadOnly = groupChatTable.isReadOnly != 0L,
                                                membershipVersion = groupChatTable.membershipVersion,
                                                members = membersQuery.executeAsList(),
                                            )
                                        }
                                }
                            combine(chatFlows) { it.toList() }
                        }
                    }
                    .flowOn(dispatcherProvider.IO)
            }
    }

    override suspend fun getActiveMembershipVersions(): Map<String, Long> {
        return withContext(dispatcherProvider.IO) {
            dbCreator.getDb().groupChatTableQueries.getAll().executeAsList()
                .filter { it.isReadOnly == 0L }
                .associate { it.id to it.membershipVersion }
        }
    }

    private suspend fun ChatsDb.insertChat(chat: ChatSM) {
        when (chat) {
            is ChatSM.GroupChat -> {
                groupChatTableQueries.insert(chat.toTable())
                chat.members.forEach { userId ->
                    groupChatMemberTableQueries.insert(
                        GroupChatMemberTable(
                            groupChatId = chat.id,
                            userId = userId,
                        ),
                    )
                }
            }
        }
    }
}

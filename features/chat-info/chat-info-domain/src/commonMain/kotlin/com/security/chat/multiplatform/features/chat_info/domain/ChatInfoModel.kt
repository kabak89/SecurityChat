package com.security.chat.multiplatform.features.chat_info.domain

import com.security.chat.multiplatform.common.core.domain.BaseModel
import com.security.chat.multiplatform.common.core.domain.ScopedModel
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.features.chat_info.domain.entity.ChatInfo
import com.security.chat.multiplatform.features.chat_info.domain.entity.errors.MemberRemovalNotAllowed
import com.security.chat.multiplatform.features.chat_info.domain.repository.ChatInfoRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import ru.kode.remo.Task0
import ru.kode.remo.Task1

public interface ChatInfoModel : ScopedModel {

    public val fetchInfo: Task0<Unit>
    public val removeMember: Task1<String, Unit>

    public fun setChatId(id: String)
    public fun getChatInfoFlow(): Flow<ChatInfo?>
}

internal class ChatInfoModelImpl(
    private val chatInfoRepository: ChatInfoRepository,
    dispatcherProvider: DispatcherProviderInterface,
) : ChatInfoModel,
    BaseModel(
        dispatcher = dispatcherProvider.Default,
    ) {

    private var chatId: String? = null

    override val fetchInfo: Task0<Unit> = task { ->
        chatInfoRepository.fetchChatInfo(checkNotNull(chatId))
    }

    override val removeMember: Task1<String, Unit> = task { memberId ->
        val id = checkNotNull(chatId)
        val chat = chatInfoRepository.getChatInfoFlow(id).first()
        if (chat == null || !chat.canManageMembers || chat.authorId == memberId) {
            throw MemberRemovalNotAllowed()
        }
        if (chat.members.any { it.id == memberId }) {
            chatInfoRepository.removeMember(chatId = id, memberId = memberId)
        }
    }

    override fun setChatId(id: String) {
        check(chatId == null)
        chatId = id
    }

    override fun getChatInfoFlow(): Flow<ChatInfo?> =
        chatInfoRepository.getChatInfoFlow(checkNotNull(chatId))
}

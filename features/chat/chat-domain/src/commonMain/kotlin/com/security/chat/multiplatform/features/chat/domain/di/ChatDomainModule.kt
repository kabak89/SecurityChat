package com.security.chat.multiplatform.features.chat.domain.di

import com.security.chat.multiplatform.features.chat.domain.CommentsModel
import com.security.chat.multiplatform.features.chat.domain.CommentsModelImpl
import com.security.chat.multiplatform.features.chat.domain.GroupChatModel
import com.security.chat.multiplatform.features.chat.domain.GroupChatModelImpl
import com.security.chat.multiplatform.features.chat.domain.MessageFeedImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.chatDomainModule() {
    scopedOf(::MessageFeedImpl)
    scopedOf(::GroupChatModelImpl) bind GroupChatModel::class
}

public fun ScopeDSL.commentsDomainModule() {
    scopedOf(::MessageFeedImpl)
    scopedOf(::CommentsModelImpl) bind CommentsModel::class
}

package com.security.chat.multiplatform.features.chat_info.domain.di

import com.security.chat.multiplatform.features.chat_info.domain.AddMemberModel
import com.security.chat.multiplatform.features.chat_info.domain.AddMemberModelImpl
import com.security.chat.multiplatform.features.chat_info.domain.ChatInfoModel
import com.security.chat.multiplatform.features.chat_info.domain.ChatInfoModelImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.chatInfoDomainModule() {
    scopedOf(::ChatInfoModelImpl) bind ChatInfoModel::class
    scopedOf(::AddMemberModelImpl) bind AddMemberModel::class
}

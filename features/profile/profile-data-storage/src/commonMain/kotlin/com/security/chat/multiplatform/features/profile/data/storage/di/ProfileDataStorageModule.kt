package com.security.chat.multiplatform.features.profile.data.storage.di

import com.security.chat.multiplatform.features.profile.data.storage.ProfileStorage
import com.security.chat.multiplatform.features.profile.data.storage.ProfileStorageImpl
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.profileDataStorageModule() {
    scoped { ProfileStorageImpl() } bind ProfileStorage::class
}

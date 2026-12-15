package com.security.chat.multiplatform.features.settings.domain.di

import com.security.chat.multiplatform.features.settings.domain.SettingsModel
import com.security.chat.multiplatform.features.settings.domain.SettingsModelImpl
import org.koin.core.module.dsl.scopedOf
import org.koin.dsl.ScopeDSL
import org.koin.dsl.bind

public fun ScopeDSL.settingsDomainModule() {
    scopedOf(::SettingsModelImpl) bind SettingsModel::class
}

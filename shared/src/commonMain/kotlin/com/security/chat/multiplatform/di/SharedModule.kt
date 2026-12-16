package com.security.chat.multiplatform.di

import com.security.chat.multiplatform.applifecycle.AppLifecycleChanger
import com.security.chat.multiplatform.applifecycle.AppLifecycleImpl
import com.security.chat.multiplatform.common.app.lifecycle.AppLifecycle
import com.security.chat.multiplatform.features.chat.data.common.ChatEventsPublisher
import com.security.chat.multiplatform.features.chat.data.common.OutgoingMessageScheduler
import com.security.chat.multiplatform.features.chat.domain.repo.ChatDraftRepo
import com.security.chat.multiplatform.features.chats.data.common.ChatRemovalCleanup
import com.security.chat.multiplatform.features.mesh.data.MeshIncomingNotifier
import com.security.chat.multiplatform.features.mesh.data.MeshMessageService
import com.security.chat.multiplatform.features.push.data.LocalChatNotifications
import com.security.chat.multiplatform.features.settings.data.common.SettingsCleanupHook
import org.koin.core.module.Module
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.binds
import org.koin.dsl.module

internal val sharedModule: Module =
    module {
        singleOf(::AppLifecycleImpl) binds arrayOf(
            AppLifecycle::class,
            AppLifecycleChanger::class,
        )
        single<SettingsCleanupHook> {
            val chatEventsPublisher: ChatEventsPublisher = get()
            val drafts: ChatDraftRepo = get()
            val outgoingMessageScheduler: OutgoingMessageScheduler = get()
            val mesh: MeshMessageService = get()
            SettingsCleanupHook {
                drafts.clearAll()
                mesh.clear()
                outgoingMessageScheduler.cancel()
                chatEventsPublisher.stop()
            }
        }
        single<ChatRemovalCleanup> {
            val scheduler: OutgoingMessageScheduler = get()
            ChatRemovalCleanup(scheduler::discardUnsentAndUpdate)
        }
        single<MeshIncomingNotifier> {
            val notifications: LocalChatNotifications = get()
            MeshIncomingNotifier(notifications::notifyMeshMessage)
        }
    }

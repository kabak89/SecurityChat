package com.security.chat.multiplatform.appfunctions

import android.app.Application
import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import com.security.chat.multiplatform.features.chat.data.DirectMessage
import com.security.chat.multiplatform.features.chat.data.DirectMessageSender
import com.security.chat.multiplatform.features.chat.ui.screens.confirmmessage.ConfirmMessageScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.android.ext.android.get
import kotlin.uuid.Uuid

public class ConfirmMessageActivity : ComponentActivity() {
    private val model: ConfirmMessageViewModel by viewModels {
        viewModelFactory {
            initializer {
                ConfirmMessageViewModel(
                    sender = application.get(),
                    message = DirectMessage(
                        senderId = requireNotNull(intent.getStringExtra(SENDER_ID)),
                        recipientId = requireNotNull(intent.getStringExtra(RECIPIENT_ID)),
                        chatId = requireNotNull(intent.getStringExtra(CHAT_ID)),
                        username = requireNotNull(intent.getStringExtra(USERNAME)),
                        text = requireNotNull(intent.getStringExtra(TEXT)),
                    ),
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            AppTheme {
                val status = model.status
                BackHandler(enabled = status == ConfirmationStatus.Sending) {}
                if (status == ConfirmationStatus.Queued) {
                    LaunchedEffect(Unit) {
                        setResult(RESULT_OK)
                        finish()
                    }
                } else if (status != ConfirmationStatus.Checking) {
                    ConfirmMessageScreen(
                        username = model.message.username,
                        text = model.message.text,
                        isSending = status == ConfirmationStatus.Sending,
                        hasFailed = status == ConfirmationStatus.Failed,
                        onSend = model::confirm,
                        onCancel = ::finish,
                    )
                }
            }
        }
    }

    public companion object {
        private const val CHAT_ID = "chatId"
        private const val SENDER_ID = "senderId"
        private const val RECIPIENT_ID = "recipientId"
        private const val USERNAME = "username"
        private const val TEXT = "text"

        @RequiresApi(36)
        public suspend fun createConfirmation(
            application: Application,
            username: String,
            text: String,
        ): PendingIntent? {
            val message = withContext(Dispatchers.IO) {
                application.get<DirectMessageSender>().prepare(username, text)
            } ?: return null
            val intent = Intent(application, ConfirmMessageActivity::class.java)
                .setIdentifier(Uuid.random().toString())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(CHAT_ID, message.chatId)
                .putExtra(SENDER_ID, message.senderId)
                .putExtra(RECIPIENT_ID, message.recipientId)
                .putExtra(USERNAME, message.username)
                .putExtra(TEXT, message.text)
            return PendingIntent.getActivity(
                application,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT,
            )
        }
    }
}

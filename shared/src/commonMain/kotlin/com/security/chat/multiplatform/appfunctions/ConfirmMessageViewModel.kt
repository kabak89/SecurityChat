package com.security.chat.multiplatform.appfunctions

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.security.chat.multiplatform.features.chat.data.DirectMessage
import com.security.chat.multiplatform.features.chat.data.DirectMessageSender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class ConfirmMessageViewModel(
    private val sender: DirectMessageSender,
    val message: DirectMessage,
) : ViewModel() {
    var status by mutableStateOf(ConfirmationStatus.Checking)
        private set

    init {
        runRequest(ConfirmationStatus.Ready) {
            sender.prepare(message.username, message.text) == message
        }
    }

    fun confirm() {
        if (status != ConfirmationStatus.Ready) return
        status = ConfirmationStatus.Sending
        runRequest(ConfirmationStatus.Queued) { sender.sendConfirmed(message) }
    }

    private fun runRequest(success: ConfirmationStatus, action: suspend () -> Boolean) {
        viewModelScope.launch {
            status = try {
                if (action()) success else ConfirmationStatus.Failed
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                ConfirmationStatus.Failed
            }
        }
    }
}

internal enum class ConfirmationStatus {
    Checking,
    Ready,
    Sending,
    Failed,
    Queued,
}

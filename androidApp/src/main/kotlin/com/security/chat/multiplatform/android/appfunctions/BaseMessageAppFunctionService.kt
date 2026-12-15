package com.security.chat.multiplatform.android.appfunctions

import android.app.PendingIntent
import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionAppUnknownException
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import com.security.chat.multiplatform.appfunctions.ConfirmMessageActivity
import kotlin.coroutines.cancellation.CancellationException

@RequiresApi(36)
@AppFunctionServiceEntryPoint(
    serviceName = "MessageAppFunctionService",
    appFunctionXmlFileName = "message_app_functions",
)
abstract class BaseMessageAppFunctionService : AppFunctionService() {

    /**
     * Requests a text message in an existing one-to-one chat in Paranoya.
     * Launch the returned intent for confirmation. Never report the message as sent
     * based on this result. Only the user can send it from the confirmation screen.
     *
     * @param username Exact case-sensitive Paranoya username of the recipient.
     * @param text Non-blank message body as specified by the user.
     * @return One-time intent to review the message and confirm or cancel sending.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun sendMessage(username: String, text: String): PendingIntent {
        if (username.isBlank() || text.isBlank()) {
            throw AppFunctionInvalidArgumentException("Provide a username and message text.")
        }
        val confirmation = try {
            ConfirmMessageActivity.createConfirmation(
                application = application,
                username = username,
                text = text,
            )
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            throw AppFunctionAppUnknownException("Could not prepare the message.")
        }
        return confirmation ?: throw AppFunctionElementNotFoundException(
            "No unique one-to-one chat is available for this username.",
        )
    }
}

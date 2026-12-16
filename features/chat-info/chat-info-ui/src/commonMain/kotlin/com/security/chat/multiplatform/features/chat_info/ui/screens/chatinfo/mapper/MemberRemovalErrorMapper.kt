package com.security.chat.multiplatform.features.chat_info.ui.screens.chatinfo.mapper

import com.security.chat.multiplatform.common.core.error.NetworkError
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.entity.UiError
import com.security.chat.multiplatform.common.core.ui.entity.resPrintableText
import com.security.chat.multiplatform.features.chat_info.domain.entity.errors.MemberRemovalNotAllowed
import securitychat.common.localization.generated.resources.chat_info_remove_error
import securitychat.common.localization.generated.resources.chat_info_remove_forbidden

internal fun memberRemovalErrorMapper(error: Throwable): UiError? {
    if (error !is MemberRemovalNotAllowed && (error as? NetworkError)?.statusCode != 403) return null
    return UiError(
        title = resPrintableText(StringRes.chat_info_remove_error),
        description = resPrintableText(StringRes.chat_info_remove_forbidden),
        image = null,
        cause = error,
    )
}

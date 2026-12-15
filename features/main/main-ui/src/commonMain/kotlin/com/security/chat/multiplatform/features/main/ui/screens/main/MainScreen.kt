package com.security.chat.multiplatform.features.main.ui.screens.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.extensions.compose.experimental.panels.ChildPanels
import com.arkivanov.decompose.extensions.compose.experimental.panels.ChildPanelsAnimators
import com.arkivanov.decompose.extensions.compose.experimental.panels.HorizontalChildPanelsLayout
import com.arkivanov.decompose.extensions.compose.experimental.stack.animation.PredictiveBackParams
import com.arkivanov.decompose.extensions.compose.experimental.stack.animation.slide
import com.arkivanov.decompose.extensions.compose.stack.animation.predictiveback.materialPredictiveBackAnimatable
import com.arkivanov.decompose.extensions.compose.subscribeAsState
import com.arkivanov.decompose.router.panels.ChildPanelsMode
import com.security.chat.multiplatform.common.core.localization.StringRes
import com.security.chat.multiplatform.common.core.ui.AppChildStack
import com.security.chat.multiplatform.common.ui.kit.theme.AppTheme
import com.security.chat.multiplatform.features.add_chat.ui.AddChatScreen
import com.security.chat.multiplatform.features.chat.ui.screens.root.ChatRootScreen
import com.security.chat.multiplatform.features.chat_info.ui.screens.root.ChatInfoRootScreen
import com.security.chat.multiplatform.features.chats.ui.screens.chats.ChatsRootScreen
import com.security.chat.multiplatform.features.main.component.api.MainComponent
import com.security.chat.multiplatform.features.settings.ui.screens.root.SettingsRootScreen
import org.jetbrains.compose.resources.stringResource
import securitychat.common.localization.generated.resources.main_select_chat

private val SplitWidth = 840.dp
private val ListWidth = 320.dp

@OptIn(ExperimentalDecomposeApi::class)
@Composable
public fun MainScreen(
    component: MainComponent,
) {
    val panels by component.panels.subscribeAsState()
    val stack = panels.details?.instance?.childStack?.subscribeAsState()?.value
    val active = stack?.active?.instance
    var fullscreenImage by remember(active) { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val split = maxWidth >= SplitWidth && !fullscreenImage &&
                (active == null || active.chatId != null)
        val mode = if (split) ChildPanelsMode.DUAL else ChildPanelsMode.SINGLE
        if (panels.mode != mode) {
            LaunchedEffect(component, mode) {
                component.setPanelMode(mode)
            }
        }
        val layout = remember(maxWidth) {
            HorizontalChildPanelsLayout(
                dualWeights = ListWidth.value to (maxWidth - ListWidth).value.coerceAtLeast(1f),
            )
        }
        ChildPanels(
            panels = panels.copy(mode = mode),
            modifier = Modifier.fillMaxSize(),
            layout = layout,
            mainChild = { ChatsRootScreen(component = it.instance) },
            detailsChild = {
                val details = it.instance
                AppChildStack(
                    modifier = Modifier.fillMaxSize().clipToBounds(),
                    stack = details.childStack,
                    backHandler = details.backHandler,
                    onBack = component::onBackClicked,
                    shouldAnimate = { child, other ->
                        val chatId = child.chatId
                        val otherId = other.chatId
                        !split || chatId == null || otherId == null || chatId == otherId
                    },
                ) { child ->
                    when (child) {
                        is MainComponent.Child.Chat -> ChatRootScreen(
                            component = child.component,
                            showBackButton = !split || !stack?.backStack.isNullOrEmpty(),
                            onFullscreenImageChanged = { fullscreenImage = it },
                        )

                        is MainComponent.Child.ChatInfo -> ChatInfoRootScreen(child.component)
                        is MainComponent.Child.AddChat -> AddChatScreen(child.component)
                        is MainComponent.Child.Settings -> SettingsRootScreen(child.component)
                    }
                }
            },
            secondPanelPlaceholder = { EmptyChatPane() },
            animators = remember {
                ChildPanelsAnimators(single = slide(), dual = null to null)
            },
            predictiveBackParams = {
                PredictiveBackParams(
                    backHandler = component.backHandler,
                    onBack = component::onBackClicked,
                    animatable = ::materialPredictiveBackAnimatable,
                )
            },
        )
        if (split) {
            VerticalDivider(
                modifier = Modifier.padding(start = ListWidth),
                color = AppTheme.colors.element.copy(alpha = 0.3f),
            )
        }
    }
}

@Preview
@Composable
internal fun EmptyChatPanePreview() {
    AppTheme {
        EmptyChatPane()
    }
}

@Composable
private fun EmptyChatPane() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppTheme.colors.backgroundPrimary)
            .systemBarsPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            modifier = Modifier
                .background(AppTheme.colors.accent.copy(alpha = 0.18f), CircleShape)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            text = stringResource(StringRes.main_select_chat),
            style = AppTheme.typography.title2,
            color = AppTheme.colors.textSecondary,
        )
    }
}

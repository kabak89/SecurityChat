package com.security.chat.multiplatform.features.root.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.pop
import com.arkivanov.decompose.router.stack.replaceAll
import com.arkivanov.decompose.value.Value
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.github.michaelbull.result.coroutines.runSuspendCatching
import com.github.michaelbull.result.onErr
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.common.core.component.SCOPE_ID_UI
import com.security.chat.multiplatform.common.core.network.LogoutErrorBroadcaster
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.log.Log
import com.security.chat.multiplatform.features.authorize.component.AuthorizeComponentImpl
import com.security.chat.multiplatform.features.authorize.component.api.AuthorizeComponent
import com.security.chat.multiplatform.features.main.component.MainComponentImpl
import com.security.chat.multiplatform.features.main.component.api.MainComponent
import com.security.chat.multiplatform.features.onboarding.component.OnboardingComponentImpl
import com.security.chat.multiplatform.features.onboarding.component.api.OnboardingComponent
import com.security.chat.multiplatform.features.push.domain.PushModel
import com.security.chat.multiplatform.features.root.component.api.RootComponent
import com.security.chat.multiplatform.features.settings.data.common.SettingsDataHelper
import com.security.chat.multiplatform.features.splash.component.SplashComponent
import com.security.chat.multiplatform.features.splash.component.SplashComponentImpl
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

public class RootComponentImpl(
    private val onCreate: () -> Unit = {},
    initialDeepLink: RootComponent.DeepLink?,
    componentContext: ComponentContext,
) : RootComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = null,
        scopeId = SCOPE_ID_UI,
    ) {

    private var deepLink: RootComponent.DeepLink? = initialDeepLink

    private val navigation: StackNavigation<Params> = StackNavigation()

    override val childStack: Value<ChildStack<*, RootComponent.Child>> =
        childStack(
            source = navigation,
            serializer = Params.serializer(),
            initialConfiguration = Params.Splash,
            handleBackButton = true,
            childFactory = { params, componentContext ->
                createChild(
                    params = params,
                    componentContext = componentContext,
                )
            },
        )

    init {
        lifecycle.doOnCreate {
            onCreate()

            val dispatcherProvider: DispatcherProviderInterface = getDiScope().get()
            val pushModel: PushModel = getDiScope().get()
            componentCoroutineScope.launch {
                pushModel.registerCurrentToken()
            }

            val logoutErrorBroadcaster: LogoutErrorBroadcaster = getDiScope().get()
            logoutErrorBroadcaster.getLogoutFlow()
                .onEach {
                    val currentChild =
                        withContext(dispatcherProvider.Main) { childStack.value.active.instance }

                    val needNavigate = when (currentChild) {
                        is RootComponent.Child.Main,
                        is RootComponent.Child.Onboarding,
                            -> true

                        is RootComponent.Child.Splash,
                        is RootComponent.Child.Authorize,
                            -> false
                    }

                    val settingsDataHelper: SettingsDataHelper = getDiScope().get()

                    runSuspendCatching {
                        settingsDataHelper.clearLocalStorages()
                    }
                        .onErr { Log.e(it) }

                    if (needNavigate) {
                        withContext(dispatcherProvider.Main) {
                            navigation.replaceAll(Params.Authorize)
                        }
                    }
                }
                .launchIn(componentCoroutineScope)
        }
    }

    override fun onBackClicked() {
        navigation.pop()
    }

    override fun handleDeepLink(link: RootComponent.DeepLink) {
        when (link) {
            is RootComponent.DeepLink.OpenGroupChat -> {
                val activeMain = childStack.value.active.instance as? RootComponent.Child.Main
                activeMain?.component?.openGroupChat(
                    chatId = link.chatId,
                    sourceMessageId = link.sourceMessageId,
                )
            }

            is RootComponent.DeepLink.SendText -> {
                val activeMain = childStack.value.active.instance as? RootComponent.Child.Main
                activeMain?.component?.handleSendText(text = link.text)
            }
        }
    }

    private fun createChild(
        params: Params,
        componentContext: ComponentContext,
    ): RootComponent.Child {
        return when (params) {
            is Params.Splash -> {
                RootComponent.Child.Splash(
                    component = createSplashComponent(componentContext = componentContext),
                )
            }

            is Params.Authorize -> {
                RootComponent.Child.Authorize(
                    component = createAuthorizeComponent(componentContext = componentContext),
                )
            }

            Params.Main -> {
                RootComponent.Child.Main(
                    component = createMainComponent(componentContext = componentContext),
                )
            }

            Params.Onboarding -> {
                RootComponent.Child.Onboarding(
                    component = createOnboardingComponent(componentContext = componentContext),
                )
            }
        }
    }

    private fun createMainComponent(componentContext: ComponentContext): MainComponent {
        val deeplinkParams = deepLink

        val params = when (deeplinkParams) {
            is RootComponent.DeepLink.OpenGroupChat -> {
                MainComponent.Params.GroupChat(
                    chatId = deeplinkParams.chatId,
                    sourceMessageId = deeplinkParams.sourceMessageId,
                )
            }

            is RootComponent.DeepLink.SendText -> {
                MainComponent.Params.ShareText(text = deeplinkParams.text)
            }

            null -> null
        }

        deepLink = null

        return MainComponentImpl(
            parentScope = getDiScope(),
            componentContext = componentContext,
            params = params,
        )
    }

    private fun createSplashComponent(
        componentContext: ComponentContext,
    ): SplashComponent {
        return SplashComponentImpl(
            parentScope = getDiScope(),
            componentContext = componentContext,
            onSplashFinished = { state ->
                when {
                    !state.isAuthorized -> navigation.replaceAll(Params.Authorize)
                    !state.isOnboardingPassed -> navigation.replaceAll(Params.Onboarding)
                    else -> navigation.replaceAll(Params.Main)
                }
            },
        )
    }

    private fun createAuthorizeComponent(
        componentContext: ComponentContext,
    ): AuthorizeComponent {
        return AuthorizeComponentImpl(
            parentScope = getDiScope(),
            componentContext = componentContext,
            onFinished = { state ->
                when (state.isOnboardingPassed) {
                    true -> navigation.replaceAll(Params.Main)
                    false -> navigation.replaceAll(Params.Onboarding)
                }
            },
        )
    }

    private fun createOnboardingComponent(
        componentContext: ComponentContext,
    ): OnboardingComponent {
        return OnboardingComponentImpl(
            parentScope = getDiScope(),
            componentContext = componentContext,
            onFinished = { navigation.replaceAll(Params.Main) },
        )
    }

    @Serializable
    private sealed interface Params {

        @Serializable
        data object Splash : Params

        @Serializable
        data object Authorize : Params

        @Serializable
        data object Main : Params

        @Serializable
        data object Onboarding : Params
    }
}

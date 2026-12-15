package com.security.chat.multiplatform.features.onboarding.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.pop
import com.arkivanov.decompose.router.stack.pushNew
import com.arkivanov.decompose.value.Value
import com.arkivanov.essenty.lifecycle.doOnCreate
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.onboarding.component.api.OnboardingComponent
import com.security.chat.multiplatform.features.onboarding.component.api.OnboardingComponent.Child.OnboardingMain
import com.security.chat.multiplatform.features.onboarding.component.api.OnboardingComponent.Child.Welcome
import com.security.chat.multiplatform.features.onboarding.data.di.onboardingDataModule
import com.security.chat.multiplatform.features.onboarding.domain.OnboardingModel
import com.security.chat.multiplatform.features.onboarding.domain.di.onboardingDomainModule
import com.security.chat.multiplatform.features.onboarding.ui.di.onboardingUiModule
import kotlinx.serialization.Serializable
import org.koin.core.scope.Scope

public class OnboardingComponentImpl(
    parentScope: Scope,
    componentContext: ComponentContext,
    private val onFinished: () -> Unit,
) : OnboardingComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_ONBOARDING,
        scopeDefinitions = {
            onboardingUiModule()
            onboardingDomainModule()
            onboardingDataModule()
        },
    ) {

    private val navigation = StackNavigation<Params>()

    init {
        doOnCreate {
            val onboardingModel: OnboardingModel = getDiScope().get()
            onboardingModel.start(parentScope = componentCoroutineScope)
        }
    }

    override val childStack: Value<ChildStack<*, OnboardingComponent.Child>> =
        childStack(
            source = navigation,
            serializer = Params.serializer(),
            initialConfiguration = Params.Welcome,
            handleBackButton = true,
            childFactory = ::createChild,
        )

    override fun onBackClicked() {
        navigation.pop()
    }

    private fun createChild(
        params: Params,
        componentContext: ComponentContext,
    ): OnboardingComponent.Child {
        return when (params) {
            Params.Welcome -> {
                Welcome(
                    component = WelcomeComponentImpl(
                        parentScope = getDiScope(),
                        componentContext = componentContext,
                        onContinueClicked = { navigation.pushNew(Params.OnboardingMain) },
                        onOnboardingFinished = onFinished,
                    ),
                )
            }

            Params.OnboardingMain -> {
                OnboardingMain(
                    component = OnboardingMainComponentImpl(
                        parentScope = getDiScope(),
                        componentContext = componentContext,
                        onOnboardingFinished = onFinished,
                    ),
                )
            }
        }
    }

    @Serializable
    private sealed class Params {
        @Serializable
        data object Welcome : Params()

        @Serializable
        data object OnboardingMain : Params()
    }
}

public const val SCOPE_ID_ONBOARDING: String = "SCOPE_ID_ONBOARDING"

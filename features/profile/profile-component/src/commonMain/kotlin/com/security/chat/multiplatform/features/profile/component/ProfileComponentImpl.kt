package com.security.chat.multiplatform.features.profile.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.pop
import com.arkivanov.decompose.router.stack.push
import com.arkivanov.decompose.value.Value
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.profile.component.api.ProfileComponent
import com.security.chat.multiplatform.features.profile.data.di.profileDataModule
import com.security.chat.multiplatform.features.profile.data.storage.di.profileDataStorageModule
import com.security.chat.multiplatform.features.profile.domain.di.profileDomainModule
import com.security.chat.multiplatform.features.profile.ui.di.profileUiModule
import com.security.chat.multiplatform.features.user.data.network.di.userDataNetworkModule
import kotlinx.serialization.Serializable
import org.koin.core.scope.Scope

public class ProfileComponentImpl(
    private val onExit: () -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : ProfileComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_PROFILE,
        scopeDefinitions = {
            profileUiModule()
            profileDomainModule()
            profileDataModule()
            profileDataStorageModule()
            userDataNetworkModule()
        },
    ) {

    private val navigation = StackNavigation<Params>()

    override val childStack: Value<ChildStack<*, ProfileComponent.Child>> =
        childStack(
            source = navigation,
            serializer = Params.serializer(),
            initialConfiguration = Params.ProfileMain,
            handleBackButton = true,
            childFactory = ::createChild,
        )

    override fun onBackClicked() {
        navigation.pop()
    }

    private fun createChild(
        params: Params,
        componentContext: ComponentContext,
    ): ProfileComponent.Child {
        return when (params) {
            Params.ProfileMain -> {
                ProfileComponent.Child.ProfileMain(
                    component = ProfileMainComponentImpl(
                        parentScope = getDiScope(),
                        componentContext = componentContext,
                        onExit = onExit,
                        onDeleteProfile = { navigation.push(Params.DeleteProfile) },
                    ),
                )
            }

            Params.DeleteProfile -> {
                ProfileComponent.Child.DeleteProfile(
                    component = DeleteProfileComponentImpl(
                        parentScope = getDiScope(),
                        componentContext = componentContext,
                        onExit = { navigation.pop() },
                    ),
                )
            }
        }
    }

    @Serializable
    private sealed class Params {

        @Serializable
        data object ProfileMain : Params()

        @Serializable
        data object DeleteProfile : Params()
    }
}

public const val SCOPE_ID_PROFILE: String = "SCOPE_ID_PROFILE"

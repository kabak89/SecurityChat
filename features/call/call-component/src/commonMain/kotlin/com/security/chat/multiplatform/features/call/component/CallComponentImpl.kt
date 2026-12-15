package com.security.chat.multiplatform.features.call.component

import com.arkivanov.decompose.ComponentContext
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.router.stack.StackNavigation
import com.arkivanov.decompose.router.stack.childStack
import com.arkivanov.decompose.router.stack.replaceAll
import com.arkivanov.decompose.value.Value
import com.security.chat.multiplatform.common.core.component.BaseComponentImpl
import com.security.chat.multiplatform.features.call.component.api.CallComponent
import kotlinx.serialization.Serializable
import org.koin.core.scope.Scope

public class CallComponentImpl(
    private val chatId: String,
    private val onBack: () -> Unit,
    parentScope: Scope,
    componentContext: ComponentContext,
) : CallComponent,
    BaseComponentImpl(
        componentContext = componentContext,
        parentScope = parentScope,
        scopeId = SCOPE_ID_CALL,
    ) {

    private val navigation = StackNavigation<Params>()

    override val childStack: Value<ChildStack<*, CallComponent.Child>> =
        childStack(
            source = navigation,
            serializer = Params.serializer(),
            initialConfiguration = Params.Permissions,
            handleBackButton = true,
            childFactory = ::createChild,
        )

    override fun onBackClicked() {
        onBack()
    }

    private fun createChild(
        params: Params,
        componentContext: ComponentContext,
    ): CallComponent.Child {
        return when (params) {
            Params.Permissions -> CallComponent.Child.Permissions(
                component = PermissionsComponentImpl(
                    parentScope = getDiScope(),
                    onBack = ::onBackClicked,
                    onGranted = { navigation.replaceAll(Params.Main) },
                    componentContext = componentContext,
                ),
            )

            Params.Main -> CallComponent.Child.Main(
                component = CallMainComponentImpl(
                    parentScope = getDiScope(),
                    chatId = chatId,
                    onBack = ::onBackClicked,
                    componentContext = componentContext,
                ),
            )
        }
    }

    @Serializable
    private sealed interface Params {
        @Serializable
        data object Permissions : Params

        @Serializable
        data object Main : Params
    }
}

private const val SCOPE_ID_CALL: String = "SCOPE_ID_CALL"

package com.security.chat.multiplatform.common.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.arkivanov.decompose.ExperimentalDecomposeApi
import com.arkivanov.decompose.extensions.compose.experimental.stack.ChildStack
import com.arkivanov.decompose.extensions.compose.experimental.stack.animation.PredictiveBackParams
import com.arkivanov.decompose.extensions.compose.experimental.stack.animation.slide
import com.arkivanov.decompose.extensions.compose.experimental.stack.animation.stackAnimation
import com.arkivanov.decompose.extensions.compose.stack.animation.predictiveback.materialPredictiveBackAnimatable
import com.arkivanov.decompose.router.stack.ChildStack
import com.arkivanov.decompose.value.Value
import com.arkivanov.essenty.backhandler.BackHandler

@OptIn(ExperimentalDecomposeApi::class)
@Composable
public fun <T : Any> AppChildStack(
    stack: Value<ChildStack<*, T>>,
    backHandler: BackHandler,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    shouldAnimate: (T, T) -> Boolean = { _, _ -> true },
    content: @Composable (child: T) -> Unit,
) {
    ChildStack(
        stack = stack,
        modifier = modifier,
        animation = stackAnimation(
            selector = { child, other, _, _ ->
                if (shouldAnimate(child.instance, other.instance)) slide() else null
            },
            predictiveBackParams = {
                PredictiveBackParams(
                    backHandler = backHandler,
                    onBack = onBack,
                    animatable = ::materialPredictiveBackAnimatable,
                )
            },
        ),
        content = { content(it.instance) },
    )
}

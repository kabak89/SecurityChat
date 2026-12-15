package com.security.chat.multiplatform.common.core.component

import androidx.lifecycle.ViewModelStore
import com.arkivanov.decompose.ComponentContext
import com.arkivanov.essenty.lifecycle.doOnDestroy
import com.security.chat.multiplatform.common.core.threading.DispatcherProviderInterface
import com.security.chat.multiplatform.common.log.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.koin.core.qualifier.Qualifier
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.ScopeDSL
import org.koin.dsl.module
import org.koin.dsl.onClose
import kotlin.uuid.Uuid

public abstract class BaseComponentImpl(
    componentContext: ComponentContext,
    parentScope: Scope?,
    scopeId: String,
    scopeDefinitions: (ScopeDSL.() -> Unit)? = null,
) : BaseComponent, ComponentContext by componentContext, DiScopeHolder {

    override val viewModelStore: ViewModelStore = ViewModelStore()

    /**
     * Unique per-instance scope id. Decompose creates a new child before destroying the removed
     * one, so two components of the same type may coexist for a short moment during navigation.
     * A fixed [scopeId] would make them collide on [org.koin.core.Koin.createScope]; the random
     * suffix keeps every instance isolated.
     */
    private val uniqueScopeId: String = "$scopeId-${Uuid.random()}"

    private val scopeQualifier: Qualifier = named(uniqueScopeId)

    private val diScope: Scope

    /** Coroutine scope bound to this component's DI scope lifecycle. */
    protected val componentCoroutineScope: CoroutineScope
        get() = diScope.get(scopeQualifier)

    init {
        Log.d { "component ${this::class.qualifiedName} created" }

        val koin = parentScope?.getKoin() ?: getKoin()
        val componentModule = module {
            scope(scopeQualifier) {
                scopeDefinitions?.invoke(this)
                scoped(scopeQualifier) {
                    val errorHandler = CoroutineExceptionHandler { _, e ->
                        Log.e(e, "error in coroutine scope in $uniqueScopeId DI scope")
                    }

                    val dispatcherProvider: DispatcherProviderInterface = get()
                    CoroutineScope(
                        dispatcherProvider.IO +
                            SupervisorJob() +
                            errorHandler +
                            CoroutineName(uniqueScopeId),
                    )
                } onClose { it?.cancel() }
            }
        }

        koin.loadModules(listOf(componentModule))
        diScope = koin.createScope(
            scopeId = uniqueScopeId,
            qualifier = scopeQualifier,
        )
        if (parentScope != null) {
            diScope.linkTo(parentScope)
        }

        Log.d { "scope $uniqueScopeId created" }

        lifecycle.doOnDestroy {
            Log.d { "component ${this::class.qualifiedName} destroyed" }
            viewModelStore.clear()

            diScope.close()
            koin.unloadModules(listOf(componentModule))

            Log.d { "scope $uniqueScopeId closed" }
        }
    }

    override fun getDiScope(): Scope = diScope
}

package io.github.nakulov.standards.task.graph

import dagger.Subcomponent
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.task.setup.SetupRunner

/** Рабочий граф папки `-C`: адаптеры с этой папкой и порты ядра. */
@Subcomponent(
    modules = [
        WorkspaceModule::class,
        AdapterModule::class,
        PortModule::class,
        SetupModule::class,
    ],
)
interface WorkspaceComponent {

    fun getSetupRunner(): SetupRunner

    fun getFactSource(): FactSource

    fun getActionExecutor(): ActionExecutor
}

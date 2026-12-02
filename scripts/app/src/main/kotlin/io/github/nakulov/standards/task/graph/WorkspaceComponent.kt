package io.github.nakulov.standards.task.graph

import dagger.Subcomponent
import io.github.nakulov.standards.action.ActionExecutor
import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.setup.Setup
import io.github.nakulov.standards.task.cli.Command

/**
 * Рабочий граф папки `-C`: адаптеры с этой папкой, порты ядра и команды над ними. Прежние команды — по имени, пока
 * их не перевели подзадачи эпика #107.
 */
@Subcomponent(
    modules = [
        WorkspaceModule::class,
        AdapterModule::class,
        PortModule::class,
        LegacyGitModule::class,
        FlowCommandModule::class,
        ToolCommandModule::class,
        SetupModule::class,
    ],
)
interface WorkspaceComponent {

    fun getCommands(): Map<String, Command>

    fun getSetup(): Setup

    fun getFactSource(): FactSource

    fun getActionExecutor(): ActionExecutor
}

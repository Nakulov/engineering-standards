package io.github.nakulov.standards.task.graph

import dagger.Component
import io.github.nakulov.standards.task.cli.TaskCommand
import io.github.nakulov.standards.task.cli.TaskLauncher

/**
 * Общий граф `task`: окружение запуска, набор подкоманд корня и всё, что не зависит от папки `-C`. Рабочий граф
 * папки — [createWorkspace]: папка известна только после разбора корня.
 */
@Component(modules = [LaunchModule::class, CliModule::class, WorkflowCliModule::class, LegacyCliModule::class])
interface TaskComponent {

    fun getTaskCommand(): TaskCommand

    fun getLauncher(): TaskLauncher

    fun createWorkspace(module: WorkspaceModule): WorkspaceComponent
}

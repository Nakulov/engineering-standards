package io.github.nakulov.standards.task.graph

import dagger.Component

/**
 * Общий граф `task`: окружение запуска и всё, что не зависит от папки `-C`. Рабочий граф папки —
 * [createWorkspace]: папка известна только после разбора корня.
 */
@Component(modules = [LaunchModule::class])
interface TaskComponent {

    fun createWorkspace(module: WorkspaceModule): WorkspaceComponent
}

package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.requireObject
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import io.github.nakulov.standards.task.update.decideUpdate
import java.nio.file.Path

private const val UPDATE_HELP = "— поставить последнюю версию task из GitHub Packages"

/**
 * `update`: последняя версия task из GitHub Packages, если она новее установленной или task не установлен. Лишний
 * аргумент — ошибка Clikt (код 2); решение — в ядре, выполнение — [runDecision].
 */
class UpdateCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "update") {

    private val directory: Path by requireObject()

    override fun help(context: Context): String {
        return UPDATE_HELP
    }

    override fun run() {
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = workspace.getFactSource()
            .getUpdateFacts()
            .decideUpdate()
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }
}

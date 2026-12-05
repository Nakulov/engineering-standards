package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.requireObject
import io.github.nakulov.standards.task.done.DoneRequest
import io.github.nakulov.standards.task.done.collectDoneFacts
import io.github.nakulov.standards.task.done.decideDone
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import java.nio.file.Path

private const val DONE_HELP = "— после слияния PR: свежий dev, ветка удалена, статус Done"

/**
 * `done`: после слияния PR ветки задачи — свежий `dev`, ветка удалена, задача в Done. Аргументов нет: лишний —
 * ошибка Clikt (код 2); решение — в ядре, выполнение — [runDecision].
 */
class DoneCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "done") {

    private val directory: Path by requireObject()

    override fun help(context: Context): String {
        return DONE_HELP
    }

    override fun run() {
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = DoneRequest.collectDoneFacts(workspace.getFactSource())
            .decideDone()
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }
}

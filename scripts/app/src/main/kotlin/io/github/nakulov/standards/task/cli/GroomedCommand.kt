package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.types.int
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import io.github.nakulov.standards.task.groomed.GroomedRequest
import io.github.nakulov.standards.task.groomed.collectGroomedFacts
import io.github.nakulov.standards.task.groomed.decideGroomed
import java.nio.file.Path

private const val GROOMED_HELP = "<N> — задача из Backlog в Groomed: груминг закончен"

/**
 * `groomed <N>`: груминг закончен — задача из Backlog в Groomed. Аргумент — в [GroomedRequest], решение — в ядре,
 * выполнение — [runDecision]; не число или лишний аргумент — ошибка Clikt (код 2).
 */
class GroomedCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "groomed") {

    private val directory: Path by requireObject()
    private val issue: Int by argument(name = "<N>").int()

    override fun help(context: Context): String {
        return GROOMED_HELP
    }

    override fun run() {
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = GroomedRequest(issue = issue).collectGroomedFacts(workspace.getFactSource())
            .decideGroomed()
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }
}

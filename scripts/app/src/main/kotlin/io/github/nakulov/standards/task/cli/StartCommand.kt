package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.validate
import com.github.ajalt.clikt.parameters.types.int
import io.github.nakulov.standards.task.git.BranchName
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import io.github.nakulov.standards.task.start.StartRequest
import io.github.nakulov.standards.task.start.collectStartFacts
import io.github.nakulov.standards.task.start.decideStart
import java.nio.file.Path

private const val START_HELP = "<N> <slug> [--long | --from long/<M>-…] [--worktree | --with-changes] — ветка " +
    "task/<N>-<slug> от origin/dev, статус In progress; --worktree — в копии .worktrees/<slug>; --with-changes — " +
    "с правками рабочей папки"

/**
 * `start <N> <slug> [--long | --from long/<M>-…] [--worktree | --with-changes]`: задача в работу — ветка задачи,
 * статус In progress. Аргументы — в [StartRequest], решение — в ядре, выполнение — [runDecision]; с `--worktree`
 * последняя строка — путь копии. Неверные аргументы — ошибка Clikt (код 2), slug не по правилам веток — сбой
 * [BranchName] (код 2).
 */
class StartCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "start") {

    private val directory: Path by requireObject()
    private val issue: Int by argument(name = "<N>").int()
    private val slug: String by argument(name = "<slug>")
    private val isLong: Boolean by option("--long", help = "ветка long/<N>-<slug>").flag()
    private val from: String? by option(
        "--from",
        metavar = "long/<M>-…",
        help = "ветка задачи — от long-ветки, PR — в неё",
    ).validate { name ->
        require(BranchName.parse(name)?.long == true) { "--from — long-ветка: long/<M>-<slug>" }
    }
    private val isWorktree: Boolean by option("--worktree", help = "ветка в копии .worktrees/<slug>").flag()
    private val isCarryingChanges: Boolean by option(
        "--with-changes",
        help = "незакоммиченные правки рабочей папки — в новую ветку задачи",
    ).flag()

    override fun help(context: Context): String {
        return START_HELP
    }

    override fun run() {
        if (isLong && from != null) throw UsageError(message = "--from не сочетается с --long")
        val request = StartRequest(
            branch = BranchName.of(
                issue = issue,
                slug = slug,
                long = isLong,
            ),
            isWorktree = isWorktree,
            isCarryingChanges = isCarryingChanges,
            from = from,
        )
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val facts = request.collectStartFacts(workspace.getFactSource())
        runDecision(
            facts.decideStart(request),
            workspace.getActionExecutor(),
            console,
        )
        // Путь копии — последней строкой: по ней скилл worktree переходит в копию. Отказ сюда не доходит.
        val copy = facts.copy
        if (copy != null) {
            console.line(copy.path)
        }
    }
}

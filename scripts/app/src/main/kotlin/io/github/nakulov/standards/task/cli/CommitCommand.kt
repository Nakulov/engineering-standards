package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import io.github.nakulov.standards.task.commit.CommitRequest
import io.github.nakulov.standards.task.commit.collectCommitFacts
import io.github.nakulov.standards.task.commit.decideCommit
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import java.nio.file.Path

private const val COMMIT_HELP = "--message-file <файл> — коммит по шаблону задачи плана: файлы — из раздела «Файлы:»"

/**
 * `commit --message-file <файл>`: коммит по шаблону задачи плана. Файл сообщения — от папки `-C`. Неверные
 * аргументы — ошибка Clikt (код 2); решение — в ядре, выполнение — [runDecision].
 */
class CommitCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "commit") {

    private val directory: Path by requireObject()
    private val messageFile: String by option(
        "--message-file",
        metavar = "<файл>",
        help = "сообщение по шаблону задачи плана",
    ).required()

    override fun help(context: Context): String {
        return COMMIT_HELP
    }

    override fun run() {
        val path = directory.resolve(messageFile)
            .toString()
        val request = CommitRequest(messagePath = path)
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = request.collectCommitFacts(workspace.getFactSource())
            .decideCommit(request)
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }
}

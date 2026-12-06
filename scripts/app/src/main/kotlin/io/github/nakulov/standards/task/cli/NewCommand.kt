package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.convert
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import io.github.nakulov.standards.task.newtask.NewRequest
import io.github.nakulov.standards.task.newtask.collectNewFacts
import io.github.nakulov.standards.task.newtask.decideNew
import java.nio.file.Path

private const val NEW_HELP = "<тип> --title «…» --body-file <файл> [--parent N] [--blocked-by N,N] — " +
    "задача по шаблону типа в Backlog"
private const val NOT_NUMBER = "не номер задачи"
private const val NUMBER_SIGN = "#"
private const val SEPARATOR = ","

/**
 * `new <тип> --title «…» --body-file <файл> [--parent N] [--blocked-by N,N]`: задача по шаблону типа в Backlog.
 * Файл тела — от папки `-C`. Неверные аргументы — ошибка Clikt (код 2); решение — в ядре, выполнение —
 * [runDecision].
 */
class NewCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "new") {

    private val directory: Path by requireObject()
    private val type: String by argument(name = "<тип>")
    private val title: String by option(
        "--title",
        metavar = "«…»",
        help = "заголовок задачи",
    ).required()
    private val bodyFile: String by option(
        "--body-file",
        metavar = "<файл>",
        help = "тело задачи по шаблону типа",
    ).required()
    private val parent: Int? by option(
        "--parent",
        metavar = "N",
        help = "подзадача #N",
    ).convert { value -> parseNumber(value) ?: fail(message = "«$value» — $NOT_NUMBER") }
    private val blockedBy: List<Int> by option(
        "--blocked-by",
        metavar = "N,N",
        help = "задачи-блокеры через запятую",
    ).convert { value ->
        value.split(SEPARATOR)
            .map { part -> parseNumber(part) ?: fail(message = "«$part» — $NOT_NUMBER") }
    }
        .default(value = emptyList())

    override fun help(context: Context): String {
        return NEW_HELP
    }

    override fun run() {
        val bodyPath = directory.resolve(bodyFile)
            .toString()
        val request = NewRequest(
            type = type,
            title = title,
            bodyPath = bodyPath,
            blockedBy = blockedBy,
            parent = parent,
        )
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = request.collectNewFacts(workspace.getFactSource())
            .decideNew(request)
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }

    // «#13» и «13» — один номер.
    private fun parseNumber(value: String): Int? {
        return value.trim()
            .removePrefix(NUMBER_SIGN)
            .toIntOrNull()
    }
}

package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import com.github.ajalt.clikt.parameters.types.int
import io.github.nakulov.standards.task.finalpr.FinalRequest
import io.github.nakulov.standards.task.finalpr.collectFinalFacts
import io.github.nakulov.standards.task.finalpr.decideFinal
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import java.nio.file.Path

private const val FINAL_HELP = "<N> --title «…» --body-file <файл> [--check «команда»]… — итоговый PR " +
    "task/<N>-final → dev из long/<N>-…"
private const val EMPTY_TITLE = "--title не может быть пустым"

/**
 * `final <N> --title «…» --body-file <файл> [--check «команда»]…`: итоговый PR `task/<N>-final` → `dev` из
 * long-ветки задачи, сразу к ревью. Файл PR — от папки `-C`. Неверные аргументы — ошибка Clikt (код 2); решение — в
 * ядре, выполнение — [runDecision].
 */
class FinalCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "final") {

    private val directory: Path by requireObject()
    private val issue: Int by argument(name = "<N>").int()
    private val title: String by option(
        "--title",
        metavar = "«…»",
        help = "заголовок PR",
    ).required()
    private val bodyFile: String by option(
        "--body-file",
        metavar = "<файл>",
        help = "текст PR по шаблону",
    ).required()
    private val checks: List<String> by option(
        "--check",
        metavar = "«команда»",
        help = "проверка до публикации, sh -c; по порядку",
    ).multiple()

    override fun help(context: Context): String {
        return FINAL_HELP
    }

    override fun run() {
        if (title.isBlank()) throw UsageError(message = EMPTY_TITLE)
        val request = FinalRequest(
            issue = issue,
            title = title,
            bodyPath = directory.resolve(bodyFile)
                .toString(),
            checks = checks,
        )
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = request.collectFinalFacts(workspace.getFactSource())
            .decideFinal(request)
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }
}

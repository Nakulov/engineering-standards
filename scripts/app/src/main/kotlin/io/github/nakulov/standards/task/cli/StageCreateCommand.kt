package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.required
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import io.github.nakulov.standards.task.stage.StageRequest
import io.github.nakulov.standards.task.stage.collectStageFacts
import io.github.nakulov.standards.task.stage.decideStage
import java.nio.file.Path

private const val CREATE_HELP = "создать веху этапа по шаблону этапа плагина"
private const val STAGE_TEMPLATE = "templates/github/stage.md"
private val DATE = Regex(pattern = "[0-9]{4}-[0-9]{2}-[0-9]{2}")

/**
 * `stage create --title «…» --body-file <файл> [--due ГГГГ-ММ-ДД]`: веха с описанием по шаблону этапа. Файл
 * описания — от папки `-C`, шаблон — от корня плагина. Неверные аргументы — ошибка Clikt (код 2); решение — в ядре,
 * выполнение — [runDecision].
 */
internal class StageCreateCommand(
    private val component: TaskComponent,
    private val console: Console,
    private val launch: Launch,
) : CoreCliktCommand(name = "create") {

    private val directory: Path by requireObject()
    private val title: String by option(
        "--title",
        metavar = "«…»",
        help = "название вехи",
    ).required()
    private val bodyFile: String by option(
        "--body-file",
        metavar = "<файл>",
        help = "описание этапа по шаблону этапа",
    ).required()
    private val due: String? by option(
        "--due",
        metavar = "ГГГГ-ММ-ДД",
        help = "срок вехи; без опции срока нет",
    )

    override fun help(context: Context): String {
        return CREATE_HELP
    }

    override fun run() {
        val date = due
        if (date != null && !DATE.matches(input = date)) {
            throw UsageError(message = "срок «$date» — в формате ГГГГ-ММ-ДД")
        }
        val request = StageRequest(
            title = title,
            bodyPath = directory.resolve(bodyFile)
                .toString(),
            templatePath = launch.pluginRoot.resolve(STAGE_TEMPLATE)
                .toString(),
            due = date,
        )
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = request.collectStageFacts(workspace.getFactSource())
            .decideStage(request)
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }
}

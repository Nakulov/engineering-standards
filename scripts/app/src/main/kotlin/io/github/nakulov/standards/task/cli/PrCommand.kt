package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.multiple
import com.github.ajalt.clikt.parameters.options.option
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import io.github.nakulov.standards.task.pr.PrRequest
import io.github.nakulov.standards.task.pr.collectPrFacts
import io.github.nakulov.standards.task.pr.decidePr
import java.nio.file.Path

private const val PR_HELP = "--title «…» --body-file <файл> [--check «команда»]… [--part] | --ready — черновик PR " +
    "по шаблону; --ready — к ревью"
private const val PUBLISH_REQUIRED = "нужны --title «…» и --body-file <файл>"
private const val READY_ALONE = "--ready — без других опций"

/**
 * `pr --title «…» --body-file <файл> [--check «команда»]… [--part] | --ready`: черновик PR по шаблону или перевод в
 * ревью. Файл PR — от папки `-C`. Неверные аргументы — ошибка Clikt (код 2); решение — в ядре, выполнение —
 * [runDecision].
 */
class PrCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "pr") {

    private val directory: Path by requireObject()
    private val title: String? by option(
        "--title",
        metavar = "«…»",
        help = "заголовок PR",
    )
    private val bodyFile: String? by option(
        "--body-file",
        metavar = "<файл>",
        help = "текст PR по шаблону",
    )
    private val checks: List<String> by option(
        "--check",
        metavar = "«команда»",
        help = "проверка до публикации, sh -c; по порядку",
    ).multiple()
    private val isPart: Boolean by option("--part", help = "Part of вместо Closes").flag()
    private val isReady: Boolean by option("--ready", help = "черновик — в ревью").flag()

    override fun help(context: Context): String {
        return PR_HELP
    }

    override fun run() {
        val request = createRequest()
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = request.collectPrFacts(workspace.getFactSource())
            .decidePr(request)
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }

    // Режимы взаимоисключающие: --ready без других опций, без --ready нужны заголовок и файл PR.
    private fun createRequest(): PrRequest {
        if (isReady) return createReadyRequest()
        val prTitle = title
        val prBodyFile = bodyFile
        if (prTitle.isNullOrBlank() || prBodyFile == null) throw UsageError(message = PUBLISH_REQUIRED)
        return PrRequest.Publish(
            title = prTitle,
            bodyPath = directory.resolve(prBodyFile)
                .toString(),
            checks = checks,
            isPart = isPart,
        )
    }

    private fun createReadyRequest(): PrRequest {
        val hasPublishOptions = title != null || bodyFile != null || checks.isNotEmpty() || isPart
        if (hasPublishOptions) throw UsageError(message = READY_ALONE)
        return PrRequest.Ready
    }
}

package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import io.github.nakulov.standards.task.release.decideDraft
import java.nio.file.Path

private const val RELEASE_HELP = "--draft — черновик выпуска: прошлый тег, номера следующего, изменения после него"
private const val NO_FORM = "укажите --draft"

/**
 * `release --draft`: черновик выпуска по истории `origin/dev`. Без `--draft` или с лишним аргументом — ошибка Clikt
 * (код 2); решение — в ядре, выполнение — [runDecision].
 */
class ReleaseCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "release") {

    private val directory: Path by requireObject()
    private val isDraft: Boolean by option("--draft", help = "черновик выпуска").flag()

    override fun help(context: Context): String {
        return RELEASE_HELP
    }

    override fun run() {
        if (!isDraft) throw UsageError(message = NO_FORM)
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val decision = workspace.getFactSource()
            .getReleaseHistory()
            .decideDraft()
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }
}

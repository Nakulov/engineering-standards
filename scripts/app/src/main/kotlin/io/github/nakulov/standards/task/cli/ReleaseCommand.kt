package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.UsageError
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.optional
import com.github.ajalt.clikt.parameters.options.flag
import com.github.ajalt.clikt.parameters.options.option
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import io.github.nakulov.standards.task.release.ReleaseRequest
import io.github.nakulov.standards.task.release.collectReleaseFacts
import io.github.nakulov.standards.task.release.decideDraft
import io.github.nakulov.standards.task.release.decideRelease
import java.nio.file.Path

private const val RELEASE_HELP = "--draft | <версия> --notes-file <файл> — черновик выпуска или тег vX.Y.Z с заметками"
private const val DRAFT_WITH_RELEASE = "--draft — без номера версии и --notes-file"
private const val NO_FORM = "укажите --draft или <версия> --notes-file <файл>"

/**
 * `release --draft`: черновик выпуска по истории `origin/dev`; `release <версия> --notes-file <файл>`: тег выпуска с
 * заметками. Файл заметок — от папки `-C`. Смешанная или неполная форма — ошибка Clikt (код 2); решение — в ядре,
 * выполнение — [runDecision].
 */
class ReleaseCommand(
    private val component: TaskComponent,
    private val console: Console,
) : CoreCliktCommand(name = "release") {

    private val directory: Path by requireObject()
    private val isDraft: Boolean by option("--draft", help = "черновик выпуска").flag()
    private val version: String? by argument(name = "<версия>").optional()
    private val notesFile: String? by option(
        "--notes-file",
        metavar = "<файл>",
        help = "заметки выпуска",
    )

    override fun help(context: Context): String {
        return RELEASE_HELP
    }

    override fun run() {
        val request = createRequest()
        val workspace = component.createWorkspace(WorkspaceModule(directory))
        val source = workspace.getFactSource()
        val decision = if (request == null) {
            source.getReleaseHistory()
                .decideDraft()
        } else {
            request.collectReleaseFacts(source)
                .decideRelease(request)
        }
        runDecision(
            decision,
            workspace.getActionExecutor(),
            console,
        )
    }

    // Запрос выпуска; форма --draft — null. Смешанная или неполная форма — ошибка Clikt.
    private fun createRequest(): ReleaseRequest? {
        val number = version
        val notes = notesFile
        if (isDraft) {
            if (number != null || notes != null) throw UsageError(message = DRAFT_WITH_RELEASE)
            return null
        }
        if (number == null || notes == null) throw UsageError(message = NO_FORM)
        val notesPath = directory.resolve(notes)
            .toString()
        return ReleaseRequest(version = number, notesPath = notesPath)
    }
}

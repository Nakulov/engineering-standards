package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.arguments.multiple
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import java.nio.file.Path

private const val SETUP_HELP =
    "[--check | --confirm] — настройка репозитория по стандарту; --check — только сверить: " +
        "0 — соответствует, 1 — отклонения"

/**
 * Прежний `setup` под корнем Clikt до #165: аргументы — как есть, код выхода `Setup` — через [ProgramResult]
 * (1 — отклонения или нужен `--confirm`).
 */
class LegacySetupCommand(
    private val component: TaskComponent,
) : CoreCliktCommand(name = "setup") {

    override val treatUnknownOptionsAsArgs: Boolean = true

    private val directory: Path by requireObject()
    private val args: List<String> by argument(name = "<аргументы>").multiple()

    override fun help(context: Context): String {
        return SETUP_HELP
    }

    override fun run() {
        val code = component.createWorkspace(WorkspaceModule(directory)).getSetup()
            .run(args)
        throw ProgramResult(statusCode = code)
    }
}

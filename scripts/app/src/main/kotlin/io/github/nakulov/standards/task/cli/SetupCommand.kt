package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.ProgramResult
import com.github.ajalt.clikt.core.requireObject
import com.github.ajalt.clikt.parameters.groups.default
import com.github.ajalt.clikt.parameters.groups.mutuallyExclusiveOptions
import com.github.ajalt.clikt.parameters.groups.single
import com.github.ajalt.clikt.parameters.options.option
import com.github.ajalt.clikt.parameters.options.switch
import io.github.nakulov.standards.setup.SetupMode
import io.github.nakulov.standards.task.graph.TaskComponent
import io.github.nakulov.standards.task.graph.WorkspaceModule
import java.nio.file.Path

private const val SETUP_HELP =
    "[--check | --confirm] — настройка репозитория по стандарту; --check — только сверить: " +
        "0 — соответствует, 1 — отклонения"

/**
 * `setup`: приводит репозиторий папки `-C` к стандарту или только сверяет. Режим — из взаимоисключающих флагов: оба
 * сразу — ошибка Clikt (код 2), ни одного — применить. Код 1 исполнителя — через [ProgramResult].
 */
class SetupCommand(
    private val component: TaskComponent,
) : CoreCliktCommand(name = "setup") {

    private val directory: Path by requireObject()

    // Опции группы Clikt — только nullable: флаг — switch с одним ключом; single() не даёт молча взять последний.
    private val mode: SetupMode by mutuallyExclusiveOptions(
        option(help = "только сверить: 0 — соответствует, 1 — отклонения").switch("--check" to SetupMode.CHECK),
        option(help = "применить, включая удаляющие действия").switch("--confirm" to SetupMode.CONFIRM),
    ).single()
        .default(SetupMode.APPLY)

    override fun help(context: Context): String {
        return SETUP_HELP
    }

    override fun run() {
        val code = component.createWorkspace(WorkspaceModule(directory)).getSetupRunner()
            .run(mode)
        if (code != 0) throw ProgramResult(statusCode = code)
    }
}

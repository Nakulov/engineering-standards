package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.Context
import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.obj
import com.github.ajalt.clikt.core.parse
import com.github.ajalt.clikt.core.subcommands
import com.github.ajalt.clikt.parameters.options.check
import com.github.ajalt.clikt.parameters.options.convert
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
import java.nio.file.Path
import kotlin.io.path.isDirectory

private const val HELP = "механика процесса: ветки, PR, доска"

/**
 * Корень `task`: опция `-C <папка>`, как у `git -C`, и подкоманды из графа. Папка — в контексте Clikt: подкоманда
 * берёт её `requireObject` и строит от неё рабочий граф. [execute] — разбор Clikt `parse`.
 */
class TaskCommand(
    launch: Launch,
    commands: Set<CoreCliktCommand>,
) : CoreCliktCommand(name = "task"),
    RootCommand {

    private val directory: Path by option(
        "-C",
        metavar = "<папка>",
        help = "работать в указанной папке, как git -C",
    ).convert { value -> launch.directory.resolve(value) }
        .default(launch.directory)
        .check(message = "нет такой папки — проверьте путь") { path -> path.isDirectory() }

    init {
        // Порядок набора Dagger не гарантирован — справка по имени.
        subcommands(commands.sortedBy { command -> command.commandName })
    }

    override fun help(context: Context): String {
        return HELP
    }

    override fun run() {
        currentContext.obj = directory
    }

    override fun execute(args: List<String>) {
        parse(args)
    }
}

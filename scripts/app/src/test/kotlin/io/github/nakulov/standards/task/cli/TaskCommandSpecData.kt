package io.github.nakulov.standards.task.cli

import com.github.ajalt.clikt.core.CoreCliktCommand
import com.github.ajalt.clikt.core.CoreNoOpCliktCommand
import java.nio.file.Path

const val UPDATE = "update"
const val CHILD_DIRECTORY = "child"
const val MISSING_DIRECTORY = "missing"
const val HELP_OPTION = "--help"

// Справка Clikt с ошибкой разбора корня — «Usage: …», пустая строка, «Error: …»; запуск печатает последнюю строку.
const val NO_DIRECTORY_HELP = """Usage: task [<options>] <command> [<args>]...

Error: option -C requires a value"""
const val MISSING_DIRECTORY_HELP = """Usage: task [<options>] <command> [<args>]...

Error: invalid value for -C: нет такой папки — проверьте путь"""
const val UNKNOWN_COMMAND_HELP = """Usage: task [<options>] <command> [<args>]...

Error: no such subcommand nope"""

// Справка корня с подкомандами без описаний: её печатают и `task` без аргументов, и `task --help`; команды — по имени.
const val ROOT_HELP = """Usage: task [<options>] <command> [<args>]...

  механика процесса: ветки, PR, доска

Options:
  -C=<папка>  работать в указанной папке, как git -C
  -h, --help  Show this message and exit

Commands:
  start
  update"""

// Справка подкоманды, а не корня: Clikt берёт её у команды из контекста ошибки — `task start --help`.
const val START_HELP = """Usage: task start [<options>]

Options:
  -h, --help  Show this message and exit"""

fun makeLaunch(directory: Path): Launch {
    return Launch(
        directory = directory,
        debug = false,
        home = directory,
        path = "",
        tempDirectory = directory,
        pluginRoot = directory,
    )
}

// Подкоманды — настоящие команды Clikt без действий: спека проверяет корень, а не подкоманду.
fun makeUpdateCommand(): CoreCliktCommand {
    return CoreNoOpCliktCommand(name = UPDATE)
}

fun makeStartCommand(): CoreCliktCommand {
    return CoreNoOpCliktCommand(name = START)
}

fun makeNoArgs(): List<String> {
    return emptyList()
}

fun makeHelpArgs(): List<String> {
    return listOf(element = HELP_OPTION)
}

fun makeStartHelpArgs(): List<String> {
    return listOf(START, HELP_OPTION)
}

fun makeNoDirectoryArgs(): List<String> {
    return listOf(element = "-C")
}

fun makeMissingDirectoryArgs(): List<String> {
    return listOf("-C", MISSING_DIRECTORY, START)
}

fun makeUnknownCommandArgs(): List<String> {
    return listOf(element = "nope")
}

fun makeChildStartArgs(): List<String> {
    return listOf("-C", CHILD_DIRECTORY, START)
}

fun makeStartCommandArgs(): List<String> {
    return listOf(element = START)
}

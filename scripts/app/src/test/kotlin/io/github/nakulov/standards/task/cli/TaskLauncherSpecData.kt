package io.github.nakulov.standards.task.cli

import java.nio.file.Path

const val CHILD_DIRECTORY = "child"
const val MISSING_DIRECTORY = "missing"
const val NO_DIRECTORY_LINE = "Error: option -C requires a value"
const val MISSING_DIRECTORY_LINE = "Error: invalid value for -C: нет такой папки — проверьте путь"
const val UNKNOWN_COMMAND_LINE = "Error: no such subcommand nope"
const val REFUSAL_MESSAGE = "#164 не в Groomed — сначала task groomed 164"
const val FAILURE_LINE = "сбой скрипта: java.lang.IllegalStateException: сломалось — подробности: TASK_DEBUG=1"
const val FAILURE_MESSAGE = "сломалось"

// Справка корня с одной подкомандой start: её печатают и `task` без аргументов, и `task --help`.
const val ROOT_HELP = """Usage: task [<options>] <command> [<args>]...

  механика процесса: ветки, PR, доска

Options:
  -C=<папка>  работать в указанной папке, как git -C
  -h, --help  Show this message and exit

Commands:
  start  <N> <slug> — ветка задачи"""

fun makeNoArgs(): List<String> {
    return emptyList()
}

fun makeHelpArgs(): List<String> {
    return listOf(element = "--help")
}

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
    return listOf("-C", CHILD_DIRECTORY, START) + makeStartArgs()
}

fun makeStartCommandArgs(): List<String> {
    return listOf(START) + makeStartArgs()
}

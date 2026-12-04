package io.github.nakulov.standards.task.shell

import java.nio.file.Path
import kotlin.io.path.Path
import kotlin.io.path.createDirectories

const val MISSING_TOOL_MESSAGE = "не найдена команда no-such-tool — установите: brew install no-such-tool"
const val WORK_DIRECTORY_NAME = "process-shell-spec"
const val STDIN_TEXT = "{\"name\":\"ошибка\"}"

// Процессу нужна настоящая папка на диске: ProcessBuilder не запускает процесс в папке Jimfs.
// Своя подпапка с известным именем: по выводу pwd видно, что процесс запущен в ней, а не в папке Gradle.
@Suppress("ForbiddenMethodCall")
fun makeWorkDirectory(): Path {
    return Path(System.getProperty(/* key = */ "java.io.tmpdir"), WORK_DIRECTORY_NAME).createDirectories()
}

// Имя, а не путь: на macOS tmpdir — симлинк, полный путь из pwd -P с ним не совпадёт.
fun makeDirectoryNameCommand(): List<String> {
    return listOf(
        "sh",
        "-c",
        "basename \"$(pwd -P)\"",
    )
}

fun makeDirectoryNameResult(): ShellResult {
    return ShellResult(code = 0, out = "process-shell-spec\n", err = "")
}

fun makeEchoCommand(): List<String> {
    return listOf("echo", "привет")
}

fun makeEchoResult(): ShellResult {
    return ShellResult(code = 0, out = "привет\n", err = "")
}

fun makeErrorCommand(): List<String> {
    return listOf(
        "sh",
        "-c",
        "echo ошибка >&2; exit 3",
    )
}

fun makeErrorResult(): ShellResult {
    return ShellResult(code = 3, out = "", err = "ошибка\n")
}

fun makeMissingToolCommand(): List<String> {
    return listOf("no-such-tool", "--version")
}

fun makeCatCommand(): List<String> {
    return listOf(element = "cat")
}

fun makeCatResult(): ShellResult {
    return ShellResult(code = 0, out = "{\"name\":\"ошибка\"}", err = "")
}

// Процесс выходит, не читая stdin: запись ввода может упасть, run всё равно отдаёт код и stderr процесса.
fun makeEarlyExitCommand(): List<String> {
    return listOf(
        "sh",
        "-c",
        "echo причина >&2; exit 4",
    )
}

fun makeEarlyExitResult(): ShellResult {
    return ShellResult(code = 4, out = "", err = "причина\n")
}

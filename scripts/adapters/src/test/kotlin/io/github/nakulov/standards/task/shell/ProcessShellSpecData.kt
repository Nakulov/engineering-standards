package io.github.nakulov.standards.task.shell

import java.nio.file.Path
import kotlin.io.path.Path

const val MISSING_TOOL_MESSAGE = "не найдена команда no-such-tool — установите: brew install no-such-tool"

// Процессу нужна настоящая папка на диске: ProcessBuilder не запускает процесс в папке Jimfs.
@Suppress("ForbiddenMethodCall")
fun makeWorkDirectory(): Path {
    return Path(System.getProperty(/* key = */ "java.io.tmpdir"))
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

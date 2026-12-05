package io.github.nakulov.standards.task.action

import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.task.shell.ShellResult

const val CHECK_HANDLER_COMMAND = "./gradlew build"
const val CHECK_HANDLER_FAILED_MESSAGE = "проверка «./gradlew build» не прошла — исправьте: BUILD FAILED in 3s"
const val CHECK_HANDLER_SILENT_MESSAGE = "проверка «./gradlew build» не прошла — исправьте: "

fun makeHandlerCheck(): CheckAction.RunCheck {
    return CheckAction.RunCheck(command = CHECK_HANDLER_COMMAND)
}

fun makeCheckShellCommand(): List<String> {
    return listOf(
        "sh",
        "-c",
        CHECK_HANDLER_COMMAND,
    )
}

fun makePassedCheckResult(): ShellResult {
    return ShellResult(
        code = 0,
        out = "BUILD SUCCESSFUL in 3s\n",
        err = "",
    )
}

// Хвост — последняя непустая строка out + err: пустые строки в конце пропускаются.
fun makeFailedCheckResult(): ShellResult {
    return ShellResult(
        code = 1,
        out = "> Task :core:test FAILED\n",
        err = "BUILD FAILED in 3s\n\n",
    )
}

fun makeErrOnlyCheckResult(): ShellResult {
    return ShellResult(
        code = 1,
        out = "",
        err = "BUILD FAILED in 3s\n",
    )
}

fun makeBlankTailCheckResult(): ShellResult {
    return ShellResult(
        code = 1,
        out = "> Task :core:test FAILED\nBUILD FAILED in 3s\n",
        err = "  \n\t\n",
    )
}

fun makeSilentCheckResult(): ShellResult {
    return ShellResult(
        code = 1,
        out = "",
        err = "",
    )
}

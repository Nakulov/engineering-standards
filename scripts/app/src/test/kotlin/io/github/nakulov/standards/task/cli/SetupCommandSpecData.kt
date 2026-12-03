package io.github.nakulov.standards.task.cli

const val SETUP_DEVIATION = 1

fun makeNoSetupArgs(): List<String> {
    return emptyList()
}

fun makeCheckArgs(): List<String> {
    return listOf(element = "--check")
}

fun makeConfirmArgs(): List<String> {
    return listOf(element = "--confirm")
}

fun makeBothFlagsArgs(): List<String> {
    return listOf("--check", "--confirm")
}

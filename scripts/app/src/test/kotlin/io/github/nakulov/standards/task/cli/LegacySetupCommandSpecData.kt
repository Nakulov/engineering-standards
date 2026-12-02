package io.github.nakulov.standards.task.cli

const val SETUP_FAILING = 1

fun makeSetupArgs(): List<String> {
    return listOf(element = "--check")
}

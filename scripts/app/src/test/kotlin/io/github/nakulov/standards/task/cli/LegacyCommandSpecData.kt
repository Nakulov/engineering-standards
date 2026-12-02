package io.github.nakulov.standards.task.cli

import java.nio.file.Path
import kotlin.io.path.createTempDirectory

// Общие данные спек пакета cli: makeWorkDirectory берут и LegacySetupCommandSpec, TaskLauncherSpec;
// START, START_USAGE, makeStartArgs — и TaskLauncherSpec.
const val START = "start"
const val START_USAGE = "<N> <slug> — ветка задачи"
const val WORK_DIRECTORY_PREFIX = "legacy-command-spec"

fun makeWorkDirectory(): Path {
    return createTempDirectory(prefix = WORK_DIRECTORY_PREFIX)
}

fun makeStartArgs(): List<String> {
    return listOf("164", "clikt-dagger-root", "--long")
}

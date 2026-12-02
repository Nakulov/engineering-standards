package io.github.nakulov.standards.task.graph

import io.github.nakulov.standards.task.cli.Launch
import java.nio.file.Path
import kotlin.io.path.createTempDirectory

const val WORK_DIRECTORY_PREFIX = "workspace-component-spec"

// Папка на диске, а не Jimfs: прежние команды переводят пути в File (StageCommand, CommitCommand, PlanCommand).
fun makeWorkDirectory(): Path {
    return createTempDirectory(prefix = WORK_DIRECTORY_PREFIX)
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

fun makeLegacyCommandNames(): Set<String> {
    return setOf(
        "commit",
        "done",
        "final",
        "groomed",
        "new",
        "plan",
        "pr",
        "stage",
        "start",
        "update",
    )
}

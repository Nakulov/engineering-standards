package io.github.nakulov.standards.task.graph

import io.github.nakulov.standards.task.cli.Launch
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.writeText

const val WORK_DIRECTORY_PREFIX = "workspace-component-spec"
const val COMMIT_COMMAND = "commit"
const val DONE_COMMAND = "done"
const val FINAL_COMMAND = "final"
const val GROOMED_COMMAND = "groomed"
const val NEW_COMMAND = "new"
const val PLAN_COMMAND = "plan"
const val PR_COMMAND = "pr"
const val STAGE_COMMAND = "stage"
const val START_COMMAND = "start"
const val UPDATE_COMMAND = "update"
const val BOARD_TEMPLATE = "templates/github/board.yml"
const val BOARD_TEMPLATE_TEXT = "owner: owner\nnumber: 1\n"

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
        COMMIT_COMMAND,
        DONE_COMMAND,
        FINAL_COMMAND,
        GROOMED_COMMAND,
        NEW_COMMAND,
        PLAN_COMMAND,
        PR_COMMAND,
        STAGE_COMMAND,
        START_COMMAND,
        UPDATE_COMMAND,
    )
}

// Папка плагина с шаблоном доски: граф читает его, когда собирает шаги setup.
fun makePluginDirectory(): Path {
    val directory = makeWorkDirectory()
    val file = directory.resolve(BOARD_TEMPLATE)
    file.parent
        .createDirectories()
    file.writeText(text = BOARD_TEMPLATE_TEXT)
    return directory
}

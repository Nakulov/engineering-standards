package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.fact.Workspace

const val COMMIT_COMMAND_PATH = "/work/message.txt"
const val COMMIT_COMMAND_RELATIVE_PATH = "message.txt"
const val COMMIT_COMMAND_ADDED_BASE = "origin/dev"
const val COMMIT_COMMAND_FILE = "scripts/a.kt"
const val COMMIT_COMMAND_OPTION = "--message-file"
const val COMMIT_COMMAND_TITLE = "Поправить опечатку"
const val COMMIT_COMMAND_TEXT = "$COMMIT_COMMAND_TITLE\n\nФайлы:\n- `scripts/a.kt` — опечатка\n"
const val COMMIT_COMMAND_REPORT = "коммит: $COMMIT_COMMAND_TITLE"

fun makeCommitCommandArgs(): List<String> {
    return listOf(COMMIT_COMMAND_OPTION, COMMIT_COMMAND_PATH)
}

// Файл сообщения от папки -C (COMMAND_DIRECTORY): тот же /work/message.txt.
fun makeRelativeCommitCommandArgs(): List<String> {
    return listOf(COMMIT_COMMAND_OPTION, COMMIT_COMMAND_RELATIVE_PATH)
}

fun makeNoCommitCommandArgs(): List<String> {
    return emptyList()
}

fun makeValuelessCommitCommandArgs(): List<String> {
    return listOf(element = COMMIT_COMMAND_OPTION)
}

fun makeExtraCommitCommandArgs(): List<String> {
    return listOf(
        COMMIT_COMMAND_OPTION,
        COMMIT_COMMAND_PATH,
        "extra",
    )
}

fun makeCommitCommandWorkspace(): Workspace {
    return Workspace(
        root = COMMAND_DIRECTORY,
        mainRoot = COMMAND_DIRECTORY,
        commonDir = "/work/.git",
        isWorktree = false,
        isClean = false,
        changes = listOf(element = COMMIT_COMMAND_FILE),
        currentBranch = "task/209-new-commit-core",
        worktrees = listOf(element = COMMAND_DIRECTORY),
    )
}

fun makeCommitCommandAction(): GitAction.CommitPaths {
    return GitAction.CommitPaths(
        title = COMMIT_COMMAND_TITLE,
        paths = listOf(element = COMMIT_COMMAND_FILE),
        messageFile = COMMIT_COMMAND_PATH,
    )
}

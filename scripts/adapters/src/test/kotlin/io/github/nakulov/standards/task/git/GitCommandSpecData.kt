package io.github.nakulov.standards.task.git

import io.github.nakulov.standards.task.shell.ShellResult

const val REVISION = "abc123"
const val WORKTREE_PATH = "/repo/.worktrees/x"
const val COPY_PATH = "/copy"
const val LISTED_FILE = "local.properties"
const val DEV_BRANCH = "dev"
const val INVALID_REFERENCE_MESSAGE = "git switch: fatal: invalid reference: dev"

fun makeRevParseArgs(): List<String> {
    return listOf("rev-parse", "HEAD")
}

fun makeListFilesArgs(): List<String> {
    return listOf(element = "ls-files")
}

fun makeRevisionResult(): ShellResult {
    return ShellResult(code = 0, out = "abc123\n", err = "")
}

fun makeFailedMergeResult(): ShellResult {
    return ShellResult(code = 1, out = "", err = "")
}

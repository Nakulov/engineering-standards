package io.github.nakulov.standards.rules

import io.github.nakulov.standards.fact.Workspace

const val BRANCH = "task/163-core-library"
const val ROOT = "/repo"
const val FIRST_REFUSAL = "первый"
private const val CHANGED_FILE = "README.md"

fun makeCleanWorkspace(): Workspace {
    return makeWorkspace(
        isClean = true,
        changes = emptyList(),
        currentBranch = BRANCH,
    )
}

fun makeDirtyWorkspace(): Workspace {
    return makeWorkspace(
        isClean = false,
        changes = listOf(CHANGED_FILE),
        currentBranch = BRANCH,
    )
}

private fun makeWorkspace(
    isClean: Boolean,
    changes: List<String>,
    currentBranch: String,
): Workspace {
    return Workspace(
        root = ROOT,
        mainRoot = ROOT,
        commonDir = "/repo/.git",
        isWorktree = false,
        isClean = isClean,
        changes = changes,
        currentBranch = currentBranch,
        worktrees = listOf(ROOT),
    )
}

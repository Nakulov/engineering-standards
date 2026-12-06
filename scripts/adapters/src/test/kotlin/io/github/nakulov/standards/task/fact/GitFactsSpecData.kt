package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.fact.Workspace

const val ROOT = "/repo"
const val COMMON_DIR = "/repo/.git"
const val WORKTREE = "/repo-7-x"
const val BRANCH = "task/7-x"
const val ORIGIN_BRANCH = "origin/task/7-x"
const val BASE_BRANCH = "long/5-big"
const val CHANGED_FILE = "README.md"
const val LONG_ISSUE = 9
const val LONG_BRANCH = "long/9-big"
const val ADDED_BASE = "origin/dev"
const val ADDED_BRANCH = "origin/task/13-final"

fun makeWorktreePaths(): List<String> {
    return listOf(ROOT, WORKTREE)
}

fun makeChangedPaths(): List<String> {
    return listOf(CHANGED_FILE)
}

fun makeCleanWorkspace(): Workspace {
    return makeWorkspace(isClean = true, changes = emptyList())
}

fun makeDirtyWorkspace(): Workspace {
    return makeWorkspace(isClean = false, changes = makeChangedPaths())
}

fun makeBranch(sync: Sync): BranchFacts {
    return makeBranchCopies(hasLocal = true, hasRemote = true, sync = sync)
}

fun makeRemoteOnlyBranch(): BranchFacts {
    return makeBranchCopies(hasLocal = false, hasRemote = true, sync = null)
}

fun makeLocalOnlyBranch(): BranchFacts {
    return makeBranchCopies(hasLocal = true, hasRemote = false, sync = null)
}

fun makeRemoteLongBranch(): BranchFacts {
    return BranchFacts(
        name = LONG_BRANCH,
        hasLocal = false,
        hasRemote = true,
    )
}

fun makeAddedPaths(): List<String> {
    return listOf("plans/pr-core.md", "scripts/core/src/main/kotlin/Pr.kt")
}

private fun makeWorkspace(isClean: Boolean, changes: List<String>): Workspace {
    return Workspace(
        root = ROOT,
        mainRoot = ROOT,
        commonDir = COMMON_DIR,
        isWorktree = false,
        isClean = isClean,
        changes = changes,
        currentBranch = BRANCH,
        worktrees = makeWorktreePaths(),
    )
}

private fun makeBranchCopies(
    hasLocal: Boolean,
    hasRemote: Boolean,
    sync: Sync?,
): BranchFacts {
    return BranchFacts(
        name = BRANCH,
        hasLocal = hasLocal,
        hasRemote = hasRemote,
        sync = sync,
        base = BASE_BRANCH,
        openedAt = WORKTREE,
    )
}

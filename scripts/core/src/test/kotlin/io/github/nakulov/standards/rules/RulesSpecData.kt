package io.github.nakulov.standards.rules

import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.lifecycle.Status

const val BRANCH = "task/163-core-library"
const val ROOT = "/repo"
const val DEV = "dev"
const val FIRST_REFUSAL = "первый"
const val PR_HINT = "task pr запускается из task/<N>-…"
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

fun makeDevWorkspace(): Workspace {
    return makeWorkspace(
        isClean = true,
        changes = emptyList(),
        currentBranch = DEV,
    )
}

fun makeDetachedWorkspace(): Workspace {
    return makeWorkspace(
        isClean = true,
        changes = emptyList(),
        currentBranch = "",
    )
}

fun makeOpenTask(): TaskFacts {
    return makeTask(isOpen = true, isEpic = false)
}

fun makeClosedTask(): TaskFacts {
    return makeTask(isOpen = false, isEpic = false)
}

fun makeEpic(): TaskFacts {
    return makeTask(isOpen = true, isEpic = true)
}

fun makeOpenPullRequest(): PullRequestFacts {
    return makePullRequest(isMerged = false)
}

fun makeMergedPullRequest(): PullRequestFacts {
    return makePullRequest(isMerged = true)
}

fun makeBranch(sync: Sync): BranchFacts {
    return BranchFacts(
        name = BRANCH,
        hasLocal = true,
        hasRemote = true,
        sync = sync,
        base = DEV,
        openedAt = ROOT,
    )
}

fun makeRemoteOnlyBranch(): BranchFacts {
    return BranchFacts(
        name = BRANCH,
        hasLocal = false,
        hasRemote = true,
        base = DEV,
    )
}

private fun makePullRequest(isMerged: Boolean): PullRequestFacts {
    return PullRequestFacts(
        number = 200,
        isMerged = isMerged,
        isClosingIssue = true,
    )
}

private fun makeTask(isOpen: Boolean, isEpic: Boolean): TaskFacts {
    return TaskFacts(
        number = 163,
        isOpen = isOpen,
        isEpic = isEpic,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.GROOMED,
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

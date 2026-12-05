package io.github.nakulov.standards.task.start

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.git.BranchName

const val START_ISSUE = 13
const val START_SLUG = "task-scripts"
const val START_BRANCH = "task/13-task-scripts"
const val START_DEV = "origin/dev"
const val START_ROOT = "/repo"
const val START_COPY = "/repo/.worktrees/task-scripts"

fun makeHereStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = false,
        ),
        isWorktree = false,
    )
}

fun makeCopyStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = false,
        ),
        isWorktree = true,
    )
}

fun makeCleanStartWorkspace(): Workspace {
    return Workspace(
        root = START_ROOT,
        mainRoot = START_ROOT,
        commonDir = "/repo/.git",
        isWorktree = false,
        isClean = true,
        changes = emptyList(),
        currentBranch = "dev",
        worktrees = listOf(START_ROOT),
    )
}

fun makeGroomedStartTask(): TaskFacts {
    return TaskFacts(
        number = START_ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.GROOMED,
    )
}

fun makeAbsentStartBranch(): BranchFacts {
    return BranchFacts(
        name = START_BRANCH,
        hasLocal = false,
        hasRemote = false,
    )
}

fun makeAbsentStartCopy(): WorktreeCopy {
    return WorktreeCopy(
        path = START_COPY,
        isPresent = false,
        isRegistered = false,
        hasChanges = false,
    )
}

fun makeNoStartIncluded(): IncludedFiles {
    return IncludedFiles(paths = emptyList(), missing = emptyList())
}

fun makeStartRefusal(text: String): Decision.Refused {
    return Decision.Refused(text = text)
}

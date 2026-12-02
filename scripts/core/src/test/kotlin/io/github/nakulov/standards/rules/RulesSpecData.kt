package io.github.nakulov.standards.rules

import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.lifecycle.Status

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

fun makeOpenTask(): TaskFacts {
    return makeTask(isOpen = true, isEpic = false)
}

fun makeClosedTask(): TaskFacts {
    return makeTask(isOpen = false, isEpic = false)
}

fun makeEpic(): TaskFacts {
    return makeTask(isOpen = true, isEpic = true)
}

private fun makeTask(isOpen: Boolean, isEpic: Boolean): TaskFacts {
    return TaskFacts(
        number = 163,
        isOpen = isOpen,
        isEpic = isEpic,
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

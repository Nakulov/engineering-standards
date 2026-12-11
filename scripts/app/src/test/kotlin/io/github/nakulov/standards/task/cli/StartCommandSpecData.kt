package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.lifecycle.Status

const val START_COMMAND_ISSUE = 13
const val START_COMMAND_SLUG = "task-scripts"
const val START_COMMAND_BRANCH = "task/13-task-scripts"
const val START_COMMAND_LONG_BRANCH = "long/13-task-scripts"
const val START_COMMAND_FROM = "long/5-big"
const val START_COMMAND_ROOT = "/work"
const val START_COMMAND_COPY = "/work/.worktrees/task-scripts"
const val START_COMMAND_CLOSED_TEXT = "#13 закрыта"
const val START_COMMAND_CREATE_REPORT = "ветка task/13-task-scripts от origin/dev — копия /work/.worktrees/task-scripts"
const val START_COMMAND_MOVE_REPORT = "#13 → In progress"

fun makeHereStartArgs(): List<String> {
    return listOf("13", "task-scripts")
}

fun makeLongStartArgs(): List<String> {
    return listOf(
        "13",
        "task-scripts",
        "--long",
    )
}

fun makeFromStartArgs(): List<String> {
    return listOf(
        "13",
        "task-scripts",
        "--from",
        START_COMMAND_FROM,
    )
}

fun makeWorktreeStartArgs(): List<String> {
    return listOf(
        "13",
        "task-scripts",
        "--worktree",
    )
}

fun makeCarryStartArgs(): List<String> {
    return listOf(
        "13",
        "task-scripts",
        "--with-changes",
    )
}

fun makeNoStartArgs(): List<String> {
    return emptyList()
}

fun makeWordIssueStartArgs(): List<String> {
    return listOf("abc", "task-scripts")
}

fun makeExtraStartArgs(): List<String> {
    return listOf(
        "13",
        "task-scripts",
        "extra",
    )
}

// --from — не long-ветка.
fun makeTaskFromStartArgs(): List<String> {
    return listOf(
        "13",
        "task-scripts",
        "--from",
        "task/5-x",
    )
}

fun makeLongFromStartArgs(): List<String> {
    return listOf(
        "13",
        "task-scripts",
        "--long",
        "--from",
        START_COMMAND_FROM,
    )
}

fun makeBadSlugStartArgs(): List<String> {
    return listOf("13", "Bad_Slug")
}

fun makeStartCommandWorkspace(): Workspace {
    return makeWorkspaceWithChanges(isClean = true, changes = emptyList())
}

// Без --with-changes решение остановилось бы на отказе о правках, а не на закрытой задаче.
fun makeDirtyStartCommandWorkspace(): Workspace {
    return makeWorkspaceWithChanges(isClean = false, changes = listOf(element = "README.md"))
}

fun makeClosedStartCommandTask(): TaskFacts {
    return makeStartCommandTask(isOpen = false)
}

fun makeGroomedStartCommandTask(): TaskFacts {
    return makeStartCommandTask(isOpen = true)
}

fun makeAbsentStartCommandBranch(): BranchFacts {
    return BranchFacts(
        name = START_COMMAND_BRANCH,
        hasLocal = false,
        hasRemote = false,
    )
}

fun makeAbsentLongStartCommandBranch(): BranchFacts {
    return BranchFacts(
        name = START_COMMAND_LONG_BRANCH,
        hasLocal = false,
        hasRemote = false,
    )
}

fun makePushedFromStartCommandBranch(): BranchFacts {
    return BranchFacts(
        name = START_COMMAND_FROM,
        hasLocal = false,
        hasRemote = true,
    )
}

fun makeAbsentStartCommandCopy(): WorktreeCopy {
    return WorktreeCopy(
        path = START_COMMAND_COPY,
        isPresent = false,
        isRegistered = false,
        hasChanges = false,
    )
}

fun makeNoStartCommandIncluded(): IncludedFiles {
    return IncludedFiles(paths = emptyList(), missing = emptyList())
}

fun makeStartCommandCopyBranch(): BranchAction.CreateBranch {
    return BranchAction.CreateBranch(
        branch = START_COMMAND_BRANCH,
        base = "origin/dev",
        copy = START_COMMAND_COPY,
    )
}

fun makeStartCommandMove(): GitHubAction.MoveCard {
    return GitHubAction.MoveCard(issue = START_COMMAND_ISSUE, status = Status.IN_PROGRESS)
}

private fun makeStartCommandTask(isOpen: Boolean): TaskFacts {
    return TaskFacts(
        number = START_COMMAND_ISSUE,
        isOpen = isOpen,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.GROOMED,
    )
}

private fun makeWorkspaceWithChanges(isClean: Boolean, changes: List<String>): Workspace {
    return Workspace(
        root = START_COMMAND_ROOT,
        mainRoot = START_COMMAND_ROOT,
        commonDir = "/work/.git",
        isWorktree = false,
        isClean = isClean,
        changes = changes,
        currentBranch = "dev",
        worktrees = listOf(START_COMMAND_ROOT),
    )
}

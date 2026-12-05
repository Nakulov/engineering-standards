package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.lifecycle.Status

const val DONE_COMMAND_NOT_TASK_TEXT = "dev — не ветка задачи: task done запускается из task/<N>-… или long/<N>-…"

fun makeNoDoneArgs(): List<String> {
    return emptyList()
}

fun makeExtraDoneArgs(): List<String> {
    return listOf(element = "5")
}

const val DONE_COMMAND_ISSUE = 13
const val DONE_COMMAND_BRANCH = "task/13-task-scripts"

fun makeTaskDoneCommandWorkspace(): Workspace {
    return Workspace(
        root = COMMAND_DIRECTORY,
        mainRoot = COMMAND_DIRECTORY,
        commonDir = "/work/.git",
        isWorktree = false,
        isClean = true,
        changes = emptyList(),
        currentBranch = DONE_COMMAND_BRANCH,
        worktrees = listOf(element = COMMAND_DIRECTORY),
    )
}

fun makeMergedDoneCommandPullRequest(): PullRequestFacts {
    return PullRequestFacts(number = 30, isMerged = true, isClosingIssue = true)
}

fun makeClosedDoneCommandTask(): TaskFacts {
    return TaskFacts(
        number = DONE_COMMAND_ISSUE,
        isOpen = false,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.IN_PROGRESS,
    )
}

// Действия, которые решение done даёт для слитого PR последней части задачи из основной папки.
fun makeDoneCommandActions(): List<Action> {
    return listOf(
        BranchAction.UpdateDev,
        BranchAction.DeleteBranch(branch = DONE_COMMAND_BRANCH),
        GitHubAction.MoveCard(issue = DONE_COMMAND_ISSUE, status = Status.DONE),
    )
}

// Текущая ветка — dev: решение отказывает, исполнитель не нужен — проверяется разбор и вызов ядра, а не решение.
fun makeDevDoneCommandWorkspace(): Workspace {
    return Workspace(
        root = COMMAND_DIRECTORY,
        mainRoot = COMMAND_DIRECTORY,
        commonDir = "/work/.git",
        isWorktree = false,
        isClean = true,
        changes = emptyList(),
        currentBranch = "dev",
        worktrees = listOf(element = COMMAND_DIRECTORY),
    )
}

package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.fact.Workspace

const val DONE_COMMAND_NOT_TASK_TEXT = "dev — не ветка задачи: task done запускается из task/<N>-… или long/<N>-…"

fun makeNoDoneArgs(): List<String> {
    return emptyList()
}

fun makeExtraDoneArgs(): List<String> {
    return listOf(element = "5")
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

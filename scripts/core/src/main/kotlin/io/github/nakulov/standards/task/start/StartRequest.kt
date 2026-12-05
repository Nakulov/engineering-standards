package io.github.nakulov.standards.task.start

import io.github.nakulov.standards.task.git.BranchName

/**
 * Аргументы `task start`: ветка задачи [branch], [isWorktree] — ветка в копии `.worktrees/<slug>`, [from] —
 * long-ветка, от которой начинается ветка задачи (`--from`); `null` — от `origin/dev`.
 */
data class StartRequest(
    val branch: BranchName,
    val isWorktree: Boolean,
    val from: String? = null,
)

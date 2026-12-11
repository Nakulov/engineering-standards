package io.github.nakulov.standards.task.start

import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.task.git.BranchName

/**
 * Аргументы `task start`: ветка задачи [branch], [isWorktree] — ветка в копии `.worktrees/<slug>`,
 * [isCarryingChanges] — незакоммиченные правки рабочей папки переходят в новую ветку (`--with-changes`), [from] —
 * long-ветка, от которой начинается ветка задачи (`--from`); `null` — от `origin/dev`.
 */
data class StartRequest(
    val branch: BranchName,
    val isWorktree: Boolean,
    val isCarryingChanges: Boolean = false,
    val from: String? = null,
)

/**
 * Факты решения [decideStart]. Ветка `--from`, копия и файлы `.worktreeinclude` читаются, только когда нужны:
 * у каждого чтения — свой `git`.
 */
fun StartRequest.collectStartFacts(source: FactSource): StartFacts {
    return StartFacts(
        workspace = source.getWorkspace(),
        task = source.getTask(branch.issue),
        branch = source.getBranch(branch.toString()),
        fromBranch = from?.let { name -> source.getBranch(name) },
        copy = if (isWorktree) source.getCopy(branch.slug) else null,
        included = if (isWorktree) source.getIncludedFiles() else null,
    )
}

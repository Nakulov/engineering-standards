package io.github.nakulov.standards.task.start

import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.fact.WorktreeCopy

/**
 * Факты `task start`: [workspace] — рабочая папка, [task] — задача, [branch] — ветка задачи после `git fetch`;
 * [fromBranch] — long-ветка `--from`, [copy] и [included] — копия и файлы `.worktreeinclude` при `--worktree`;
 * не нужны — `null`.
 */
data class StartFacts(
    val workspace: Workspace,
    val task: TaskFacts,
    val branch: BranchFacts,
    val fromBranch: BranchFacts? = null,
    val copy: WorktreeCopy? = null,
    val included: IncludedFiles? = null,
)

package io.github.nakulov.standards.task.finalpr

import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.task.pr.PlanFile

/**
 * Факты `task final`: [workspace] — рабочая папка; запуск не из long-ветки или final этой задачи — других фактов
 * нет. [longBranch] — long-ветка задачи, `null` — её нет; [finalBranch] — итоговая ветка (может не существовать);
 * [pullRequest] — PR итоговой ветки; [task] — задача, из неё берётся статус; [plans] — планы итоговой ветки, их
 * нужно убрать до PR; [body] — текст файла PR, `null` — файла нет.
 */
data class FinalFacts(
    val workspace: Workspace,
    val longBranch: BranchFacts? = null,
    val finalBranch: BranchFacts? = null,
    val pullRequest: PullRequestFacts? = null,
    val task: TaskFacts? = null,
    val plans: List<PlanFile> = emptyList(),
    val body: String? = null,
)

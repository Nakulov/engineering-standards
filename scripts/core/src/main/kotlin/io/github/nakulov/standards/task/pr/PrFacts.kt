package io.github.nakulov.standards.task.pr

import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace

/**
 * Факты `task pr`: [workspace] — рабочая папка; не ветка задачи или long-ветка — других фактов нет. [plans] — планы
 * ветки, только для PR в `dev` с `Closes`; [pullRequest] — PR текущей ветки; [task] — задача, только с `--ready` при
 * открытом PR; [base] — база PR; [body] — текст файла PR, `null` — файла нет.
 */
data class PrFacts(
    val workspace: Workspace,
    val plans: List<PlanFile> = emptyList(),
    val pullRequest: PullRequestFacts? = null,
    val task: TaskFacts? = null,
    val base: String? = null,
    val body: String? = null,
)

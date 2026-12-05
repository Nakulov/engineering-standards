package io.github.nakulov.standards.task.plan

import io.github.nakulov.standards.fact.FactSource
import io.github.nakulov.standards.task.git.BranchName

/** Аргументы `task plan`: ветка плана [branch] и файл частей задачи [partsPath] — абсолютный путь. */
data class PlanRequest(
    val branch: BranchName,
    val partsPath: String,
) {

    val planPath: String
        get() = "plans/${branch.slug}.md"
}

/** Факты решения [decidePlan] — все, без ветвлений: порядок отказов решает [decidePlan]. */
fun PlanRequest.collectPlanFacts(source: FactSource): PlanFacts {
    return PlanFacts(
        task = source.getTask(branch.issue),
        body = source.getIssueBody(branch.issue),
        branch = source.getBranch(branch.toString()),
        plan = source.findFileText(planPath),
        parts = source.findFileText(partsPath),
    )
}

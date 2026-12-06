package io.github.nakulov.standards.task.finalpr

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.lifecycle.TaskLifecycle
import io.github.nakulov.standards.rules.Rules
import io.github.nakulov.standards.setup.InitialBranchFacts
import io.github.nakulov.standards.task.pr.PlanFile
import io.github.nakulov.standards.task.pr.PullRequestPublication
import io.github.nakulov.standards.task.pr.decidePublication

// Тот же текст, что у приватной константы Rules: она приватна, а общий текст ради одной строки не выносим.
private const val DETACHED = "HEAD отсоединён"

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

/**
 * Решение `task final`. Отказ: не long-ветка и не final этой задачи, правки в рабочей папке, нет long-ветки, PR
 * итоговой ветки уже слит, нет файла PR, текст не по шаблону. Иначе: итоговая ветка — новая от `origin/long` или
 * существующая со слитой свежей long; публикация — как у `task pr`, но PR не черновик; статус — In review.
 */
fun FinalFacts.decideFinal(request: FinalRequest): Decision {
    val refusal = Rules.findFirstRefusal(
        { findWrongBranchRefusal(request) },
        { Rules.findUncommittedRefusal(workspace) },
        { findMissingLongRefusal(request) },
        { Rules.findMergedPullRequestRefusal(pullRequest) },
        { findMissingBodyRefusal(request) },
    )
    if (refusal != null) return refusal
    return decidePublish(request)
}

private fun FinalFacts.findWrongBranchRefusal(request: FinalRequest): Decision.Refused? {
    val current = workspace.currentBranch
    if (request.isLaunchBranch(current)) return null
    val shown = current.ifEmpty { DETACHED }
    val launch = "long/${request.issue}-… или ${request.createFinalBranch()}"
    return Decision.Refused(text = "task final ${request.issue} запускается из $launch, сейчас «$shown»")
}

private fun FinalFacts.findMissingLongRefusal(request: FinalRequest): Decision.Refused? {
    if (longBranch != null) return null
    return Decision.Refused(text = "у задачи #${request.issue} нет long-ветки — итоговый PR не из чего собрать")
}

private fun FinalFacts.findMissingBodyRefusal(request: FinalRequest): Decision.Refused? {
    if (body != null) return null
    return Decision.Refused(text = "нет файла ${request.bodyPath} — сначала запишите текст PR по шаблону")
}

// Отказы выше вернулись без long-ветки, итоговой ветки и файла PR; задачу при допущенной ветке читает сбор фактов.
private fun FinalFacts.decidePublish(request: FinalRequest): Decision {
    val long = checkNotNull(longBranch)
    val target = checkNotNull(finalBranch)
    val publication = PullRequestPublication(
        head = target.name,
        base = InitialBranchFacts.DEV,
        title = request.title,
        text = checkNotNull(body),
        link = "Closes #${request.issue}",
        checks = request.checks,
        plans = plans,
        pullRequest = pullRequest,
        mainRoot = workspace.mainRoot,
        isDraft = false,
    ).decidePublication()
    if (publication !is Decision.Proceed) return publication
    // Таблица final: любой статус — In review, отказов нет.
    val status = TaskLifecycle.decideOnFinal(request.issue, checkNotNull(task).status) as Decision.Proceed
    return Decision.Proceed(
        actions = createBranchActions(long, target) + publication.actions + status.actions,
        notes = status.notes,
    )
}

// Итоговой ветки нет — от свежей origin/long; есть — перейти на неё и влить свежую long.
private fun FinalFacts.createBranchActions(long: BranchFacts, target: BranchFacts): List<Action> {
    val longRef = "origin/${long.name}"
    val merge = BranchAction.MergeInto(branch = target.name, ref = longRef)
    return when {
        !target.hasLocal && !target.hasRemote -> listOf(
            BranchAction.CreateBranch(branch = target.name, base = longRef),
        )

        workspace.currentBranch == target.name -> listOf(merge)

        else -> listOf(BranchAction.SwitchBranch(branch = target.name), merge)
    }
}

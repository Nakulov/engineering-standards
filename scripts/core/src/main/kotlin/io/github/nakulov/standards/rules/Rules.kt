package io.github.nakulov.standards.rules

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.task.git.BranchName

typealias RefusalSupplier = () -> Decision.Refused?

private const val DETACHED = "HEAD отсоединён"
private const val UNCOMMITTED = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"

/**
 * Общие правила команд `task`: правило — условие над куском фактов и текст отказа; нарушено — отказ, иначе `null`.
 * Часть текста, которая у команд разная, — параметром `hint`.
 */
object Rules {

    /** Первый отказ из [checks] по порядку; правила после него не проверяются — зависимые отказы не шумят. */
    fun findFirstRefusal(vararg checks: RefusalSupplier): Decision.Refused? {
        return checks.firstNotNullOfOrNull { check -> check() }
    }

    fun findUncommittedRefusal(workspace: Workspace): Decision.Refused? {
        if (workspace.isClean) return null
        return Decision.Refused(text = UNCOMMITTED)
    }

    fun findClosedRefusal(task: TaskFacts): Decision.Refused? {
        if (task.isOpen) return null
        return Decision.Refused(text = "#${task.number} закрыта")
    }

    /** [hint] — что делать с эпиком в этой команде, например «план — на подзадачу». */
    fun findEpicRefusal(task: TaskFacts, hint: String): Decision.Refused? {
        if (!task.isEpic) return null
        return Decision.Refused(text = "#${task.number} — эпик: $hint")
    }

    fun findDivergedRefusal(branch: BranchFacts): Decision.Refused? {
        if (branch.sync != Sync.DIVERGED) return null
        return Decision.Refused(text = "локальная ${branch.name} расходится с origin/${branch.name} — сведите вручную")
    }

    /** [hint] — как открыть PR в этой команде, например «сначала task pr». */
    fun findMissingPullRequestRefusal(
        branch: String,
        pullRequest: PullRequestFacts?,
        hint: String,
    ): Decision.Refused? {
        if (pullRequest != null) return null
        return Decision.Refused(text = "у ветки $branch нет PR — $hint")
    }

    fun findMergedPullRequestRefusal(pullRequest: PullRequestFacts?): Decision.Refused? {
        if (pullRequest == null || !pullRequest.isMerged) return null
        return Decision.Refused(text = "PR #${pullRequest.number} уже слит — task done")
    }

    fun findNotMergedPullRequestRefusal(pullRequest: PullRequestFacts?): Decision.Refused? {
        if (pullRequest == null || pullRequest.isMerged) return null
        return Decision.Refused(text = "PR #${pullRequest.number} не слит — сначала слияние")
    }

    /** [hint] — откуда запускается команда, например «task pr запускается из task/<N>-…». */
    fun findNotTaskBranchRefusal(workspace: Workspace, hint: String): Decision.Refused? {
        if (BranchName.parse(workspace.currentBranch) != null) return null
        val shown = workspace.currentBranch.ifEmpty { DETACHED }
        return Decision.Refused(text = "$shown — не ветка задачи: $hint")
    }
}

package io.github.nakulov.standards.task.done

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.lifecycle.TaskLifecycle
import io.github.nakulov.standards.rules.Rules

private const val BRANCH_HINT = "task done запускается из task/<N>-… или long/<N>-…"
private const val PULL_REQUEST_HINT = "сначала task pr"

/**
 * Факты `task done`: [workspace] — рабочая папка; не ветка задачи — других фактов нет. [isFinal] — ветка итогового
 * PR `task/<N>-final`, [pullRequest] — PR текущей ветки, [task] — задача, [longBranch] — long-ветка задачи из ветки
 * final, [copy] — копия `.worktrees/<slug>` при запуске из копии; не нужны или нет — `null`.
 */
data class DoneFacts(
    val workspace: Workspace,
    val isFinal: Boolean = false,
    val pullRequest: PullRequestFacts? = null,
    val task: TaskFacts? = null,
    val longBranch: BranchFacts? = null,
    val copy: WorktreeCopy? = null,
)

/**
 * После слияния PR ветки задачи: уход с ветки — основная папка обновляет `dev`, копия отсоединяется на `origin/dev`;
 * ветка удаляется, из ветки final — и long-ветка, локально и в `origin`; статус — по таблице `done`; своя копия
 * удаляется последней. Отказ: не ветка задачи, правки, нет PR, PR не слит, long-ветка открыта в другой папке.
 */
fun DoneFacts.decideDone(): Decision {
    val refusal = Rules.findFirstRefusal(
        { Rules.findNotTaskBranchRefusal(workspace, hint = BRANCH_HINT) },
        { Rules.findUncommittedRefusal(workspace) },
        {
            Rules.findMissingPullRequestRefusal(
                workspace.currentBranch,
                pullRequest,
                hint = PULL_REQUEST_HINT,
            )
        },
        { Rules.findNotMergedPullRequestRefusal(pullRequest) },
        { findLongOpenedRefusal() },
    )
    if (refusal != null) return refusal
    // Отказ «не ветка задачи» вернулся выше: у ветки задачи задача прочитана.
    val doneTask = checkNotNull(task)
    // В таблице done отказа нет: статус — перевод или заметка.
    val status = TaskLifecycle.decideOnDone(
        doneTask.number,
        doneTask.status,
        isLastPart = !doneTask.isOpen,
    ) as Decision.Proceed
    val leave = if (workspace.isWorktree) BranchAction.DetachCopy else BranchAction.UpdateDev
    val actions = listOf<Action>(leave, BranchAction.DeleteBranch(branch = workspace.currentBranch)) +
        createLongRemoval() + status.actions + listOfNotNull(createCopyRemoval())
    return Decision.Proceed(actions = actions, notes = findNoLongNotes(doneTask.number) + status.notes)
}

// Проверка — до удаления ветки final: после него task done уже не повторить.
private fun DoneFacts.findLongOpenedRefusal(): Decision.Refused? {
    val long = longBranch ?: return null
    val openedAt = long.openedAt ?: return null
    return Decision.Refused(
        text = "ветка ${long.name} открыта в $openedAt — переключите там ветку и повторите task done",
    )
}

// Только где ветка есть: при повторе task done одной из копий уже может не быть.
private fun DoneFacts.createLongRemoval(): List<BranchAction> {
    val long = longBranch ?: return emptyList()
    return listOfNotNull(
        if (long.hasLocal) BranchAction.DeleteBranch(branch = long.name) else null,
        if (long.hasRemote) BranchAction.DeleteRemoteBranch(branch = long.name) else null,
    )
}

private fun DoneFacts.findNoLongNotes(issue: Int): List<String> {
    if (!isFinal || longBranch != null) return emptyList()
    return listOf(element = "long-ветки задачи #$issue нет — удалена только ветка итогового PR")
}

// Копия long-ветки, где слита ветка блока, остаётся: её корень — не копия этой ветки.
private fun DoneFacts.createCopyRemoval(): BranchAction.RemoveCopy? {
    val own = copy ?: return null
    if (own.path != workspace.root) return null
    return BranchAction.RemoveCopy(copy = own.path)
}

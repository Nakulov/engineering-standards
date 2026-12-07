package io.github.nakulov.standards.task.start

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.lifecycle.TaskLifecycle
import io.github.nakulov.standards.rules.Rules

private const val EPIC_HINT = "в работу берутся его подзадачи"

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

/**
 * Задача в работу: ветка — по [StartBranchDecision], затем статус по таблице `start`; исследование — без ветки.
 * Отказ: правки в рабочей папке без `--worktree`; задача закрыта, эпик, не в Groomed или In progress (In review — без
 * ветки в `origin`), заблокирована; исследование с `--worktree`; отказы ветки и копии — [StartBranchDecision].
 */
fun StartFacts.decideStart(request: StartRequest): Decision {
    val status = TaskLifecycle.decideOnStart(
        task.number,
        task.status,
        hasBranch = branch.hasRemote,
    )
    val refusal = Rules.findFirstRefusal(
        { findUncommittedRefusal(request) },
        { Rules.findClosedRefusal(task) },
        { Rules.findEpicRefusal(task, hint = EPIC_HINT) },
        { status as? Decision.Refused },
        { findBlockedRefusal() },
    )
    if (refusal != null) return refusal
    val worktreeCopy = copy
    val work = when {
        task.isResearch -> decideResearch(request)
        worktreeCopy != null -> StartBranchDecision.decideCopy(this, request, worktreeCopy)
        else -> StartBranchDecision.decideHere(this, request)
    }
    // Отказ таблицы start вернулся выше: здесь статус — перевод или заметка.
    return createStartDecision(work, status as Decision.Proceed)
}

// С --worktree основная папка не переключается: правки в ней не мешают.
private fun StartFacts.findUncommittedRefusal(request: StartRequest): Decision.Refused? {
    if (request.isWorktree) return null
    return Rules.findUncommittedRefusal(workspace)
}

private fun StartFacts.findBlockedRefusal(): Decision.Refused? {
    if (task.openBlockers.isEmpty()) return null
    val blockers = task.openBlockers.joinToString { blocker -> "#$blocker" }
    return Decision.Refused(text = "#${task.number} заблокирована: $blockers открыты")
}

private fun StartFacts.decideResearch(request: StartRequest): Decision {
    if (request.isWorktree) return Decision.Refused(text = "#${task.number} — исследование: ветка и копия не нужны")
    val researchNote = "#${task.number} — исследование: ветка не нужна"
    return Decision.Proceed(actions = emptyList(), notes = listOf(researchNote))
}

// Действия ветки — до статуса: сбой git останавливает выполнение раньше, чем задача уйдёт в In progress.
private fun createStartDecision(work: Decision, status: Decision.Proceed): Decision {
    if (work !is Decision.Proceed) return work
    return Decision.Proceed(actions = work.actions + status.actions, notes = work.notes + status.notes)
}

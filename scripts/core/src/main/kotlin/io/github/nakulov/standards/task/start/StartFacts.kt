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
private const val CARRY_COPY_TEXT = "правки остаются в основной папке — --with-changes без --worktree"
private const val CARRY_EXISTING_TEXT = "--with-changes только для новой ветки"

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
 * Отказ: `--with-changes` с `--worktree` или для ветки, которая уже есть; правки в рабочей папке без `--worktree` и
 * `--with-changes`; задача закрыта, эпик, не в Groomed или In progress (In review — без ветки в `origin`),
 * заблокирована; исследование с `--worktree`; отказы ветки и копии — [StartBranchDecision].
 */
fun StartFacts.decideStart(request: StartRequest): Decision {
    val status = TaskLifecycle.decideOnStart(
        task.number,
        task.status,
        hasBranch = branch.hasRemote,
    )
    val refusal = Rules.findFirstRefusal(
        { findCarryRefusal(request) },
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

// Правки переходят только при создании ветки: копия их не получит, переключение на готовую ветку их не ждёт.
private fun StartFacts.findCarryRefusal(request: StartRequest): Decision.Refused? {
    if (!request.isCarryingChanges) return null
    return when {
        request.isWorktree -> Decision.Refused(text = CARRY_COPY_TEXT)
        branch.hasLocal || branch.hasRemote -> Decision.Refused(text = CARRY_EXISTING_TEXT)
        else -> null
    }
}

// С --worktree основная папка не переключается: правки в ней не мешают; с --with-changes они уходят в новую ветку.
private fun StartFacts.findUncommittedRefusal(request: StartRequest): Decision.Refused? {
    if (request.isWorktree || request.isCarryingChanges) return null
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

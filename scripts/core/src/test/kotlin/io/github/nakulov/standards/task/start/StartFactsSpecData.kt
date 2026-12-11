package io.github.nakulov.standards.task.start

import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.IncludedFiles
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.fact.WorktreeCopy
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.git.BranchName

const val START_ISSUE = 13
const val START_SLUG = "task-scripts"
const val START_BRANCH = "task/13-task-scripts"
const val START_DEV = "origin/dev"
const val START_ROOT = "/repo"
const val START_COPY = "/repo/.worktrees/task-scripts"
const val START_BLOCKER = 3
const val START_OTHER_BLOCKER = 4
const val START_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
const val START_CLOSED_TEXT = "#13 закрыта"
const val START_EPIC_TEXT = "#13 — эпик: в работу берутся его подзадачи"
const val START_BACKLOG_TEXT = "#13 в статусе «Backlog» — сначала груминг"
const val START_BLOCKED_TEXT = "#13 заблокирована: #3, #4 открыты"
const val START_RESEARCH_NOTE = "#13 — исследование: ветка не нужна"
const val START_RESEARCH_COPY_TEXT = "#13 — исследование: ветка и копия не нужны"
const val START_ALREADY_NOTE = "#13 уже In progress"
const val START_REVIEW_TEXT = "#13 в статусе «In review» — сначала груминг"
const val START_REVIEW_NOTE = "#13 уже In review"
const val START_CARRY_COPY_TEXT = "правки остаются в основной папке — --with-changes без --worktree"
const val START_CARRY_EXISTING_TEXT = "--with-changes только для новой ветки"

fun makeHereStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = false,
        ),
        isWorktree = false,
    )
}

fun makeCopyStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = false,
        ),
        isWorktree = true,
    )
}

fun makeCarryStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = false,
        ),
        isWorktree = false,
        isCarryingChanges = true,
    )
}

fun makeCopyCarryStartRequest(): StartRequest {
    return StartRequest(
        branch = BranchName(
            issue = START_ISSUE,
            slug = START_SLUG,
            long = false,
        ),
        isWorktree = true,
        isCarryingChanges = true,
    )
}

fun makeCleanStartWorkspace(): Workspace {
    return Workspace(
        root = START_ROOT,
        mainRoot = START_ROOT,
        commonDir = "/repo/.git",
        isWorktree = false,
        isClean = true,
        changes = emptyList(),
        currentBranch = "dev",
        worktrees = listOf(START_ROOT),
    )
}

fun makeGroomedStartTask(): TaskFacts {
    return TaskFacts(
        number = START_ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.GROOMED,
    )
}

fun makeAbsentStartBranch(): BranchFacts {
    return BranchFacts(
        name = START_BRANCH,
        hasLocal = false,
        hasRemote = false,
    )
}

fun makeAbsentStartCopy(): WorktreeCopy {
    return WorktreeCopy(
        path = START_COPY,
        isPresent = false,
        isRegistered = false,
        hasChanges = false,
    )
}

fun makeNoStartIncluded(): IncludedFiles {
    return IncludedFiles(paths = emptyList(), missing = emptyList())
}

fun makeStartRefusal(text: String): Decision.Refused {
    return Decision.Refused(text = text)
}

fun makeDirtyStartFacts(): StartFacts {
    return makeHereStartFacts(workspace = makeDirtyStartWorkspace(), task = makeGroomedStartTask())
}

// Две причины сразу: отказ — первая по порядку.
fun makeDirtyClosedStartFacts(): StartFacts {
    return makeHereStartFacts(workspace = makeDirtyStartWorkspace(), task = makeClosedStartTask())
}

fun makeClosedStartFacts(): StartFacts {
    return makeHereStartFacts(workspace = makeCleanStartWorkspace(), task = makeClosedStartTask())
}

fun makeEpicStartFacts(): StartFacts {
    return makeHereStartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeStartTask(
            isOpen = true,
            isEpic = true,
            isResearch = false,
            openBlockers = emptyList(),
            status = Status.GROOMED,
        ),
    )
}

fun makeBacklogStartFacts(): StartFacts {
    return makeHereStartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeStartTask(
            isOpen = true,
            isEpic = false,
            isResearch = false,
            openBlockers = emptyList(),
            status = Status.BACKLOG,
        ),
    )
}

fun makeBlockedStartFacts(): StartFacts {
    return makeHereStartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeStartTask(
            isOpen = true,
            isEpic = false,
            isResearch = false,
            openBlockers = listOf(START_BLOCKER, START_OTHER_BLOCKER),
            status = Status.GROOMED,
        ),
    )
}

fun makeResearchStartFacts(): StartFacts {
    return makeHereStartFacts(workspace = makeCleanStartWorkspace(), task = makeResearchStartTask())
}

fun makeNewStartFacts(): StartFacts {
    return makeHereStartFacts(workspace = makeCleanStartWorkspace(), task = makeGroomedStartTask())
}

fun makeInProgressStartFacts(): StartFacts {
    return makeHereStartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeStartTask(
            isOpen = true,
            isEpic = false,
            isResearch = false,
            openBlockers = emptyList(),
            status = Status.IN_PROGRESS,
        ),
    )
}

fun makeReviewStartFacts(): StartFacts {
    return makeHereStartFacts(workspace = makeCleanStartWorkspace(), task = makeReviewStartTask())
}

// Ветка задачи уже в origin: на ней правки по ревью PR.
fun makeReviewFixStartFacts(): StartFacts {
    return StartFacts(
        workspace = makeCleanStartWorkspace(),
        task = makeReviewStartTask(),
        branch = BranchFacts(
            name = START_BRANCH,
            hasLocal = true,
            hasRemote = true,
        ),
    )
}

fun makeCopyResearchStartFacts(): StartFacts {
    return makeCopyStartFacts(workspace = makeCleanStartWorkspace(), task = makeResearchStartTask())
}

// С --worktree правки основной папки не мешают.
fun makeDirtyCopyStartFacts(): StartFacts {
    return makeCopyStartFacts(workspace = makeDirtyStartWorkspace(), task = makeGroomedStartTask())
}

// Ветка задачи уже есть: правки переносятся только в новую.
fun makeDirtyExistingStartFacts(): StartFacts {
    return StartFacts(
        workspace = makeDirtyStartWorkspace(),
        task = makeGroomedStartTask(),
        branch = BranchFacts(
            name = START_BRANCH,
            hasLocal = true,
            hasRemote = true,
        ),
    )
}

// Исследование без ветки: с --with-changes отказа о правках нет, правки остаются в папке.
fun makeDirtyResearchStartFacts(): StartFacts {
    return makeHereStartFacts(workspace = makeDirtyStartWorkspace(), task = makeResearchStartTask())
}

fun makeNewStartDecision(): Decision.Proceed {
    return Decision.Proceed(actions = listOf(makeStartBranchCreate(), makeStartMove()))
}

fun makeInProgressStartDecision(): Decision.Proceed {
    return Decision.Proceed(actions = listOf(makeStartBranchCreate()), notes = listOf(START_ALREADY_NOTE))
}

fun makeReviewFixStartDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(BranchAction.SwitchBranch(branch = START_BRANCH)),
        notes = listOf(START_REVIEW_NOTE),
    )
}

fun makeResearchStartDecision(): Decision.Proceed {
    return Decision.Proceed(actions = listOf(makeStartMove()), notes = listOf(START_RESEARCH_NOTE))
}

fun makeDirtyCopyStartDecision(): Decision.Proceed {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.CreateBranch(
                branch = START_BRANCH,
                base = START_DEV,
                copy = START_COPY,
            ),
            makeStartMove(),
        ),
    )
}

private fun makeDirtyStartWorkspace(): Workspace {
    val change = "README.md"
    return Workspace(
        root = START_ROOT,
        mainRoot = START_ROOT,
        commonDir = "/repo/.git",
        isWorktree = false,
        isClean = false,
        changes = listOf(change),
        currentBranch = "dev",
        worktrees = listOf(START_ROOT),
    )
}

private fun makeClosedStartTask(): TaskFacts {
    return makeStartTask(
        isOpen = false,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.GROOMED,
    )
}

private fun makeReviewStartTask(): TaskFacts {
    return makeStartTask(
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.IN_REVIEW,
    )
}

private fun makeResearchStartTask(): TaskFacts {
    return makeStartTask(
        isOpen = true,
        isEpic = false,
        isResearch = true,
        openBlockers = emptyList(),
        status = Status.GROOMED,
    )
}

private fun makeStartTask(
    isOpen: Boolean,
    isEpic: Boolean,
    isResearch: Boolean,
    openBlockers: List<Int>,
    status: Status,
): TaskFacts {
    return TaskFacts(
        number = START_ISSUE,
        isOpen = isOpen,
        isEpic = isEpic,
        isResearch = isResearch,
        openBlockers = openBlockers,
        status = status,
    )
}

private fun makeHereStartFacts(workspace: Workspace, task: TaskFacts): StartFacts {
    return StartFacts(
        workspace = workspace,
        task = task,
        branch = makeAbsentStartBranch(),
    )
}

private fun makeCopyStartFacts(workspace: Workspace, task: TaskFacts): StartFacts {
    return StartFacts(
        workspace = workspace,
        task = task,
        branch = makeAbsentStartBranch(),
        copy = makeAbsentStartCopy(),
        included = makeNoStartIncluded(),
    )
}

private fun makeStartBranchCreate(): BranchAction.CreateBranch {
    return BranchAction.CreateBranch(branch = START_BRANCH, base = START_DEV)
}

private fun makeStartMove(): GitHubAction.MoveCard {
    return GitHubAction.MoveCard(issue = START_ISSUE, status = Status.IN_PROGRESS)
}

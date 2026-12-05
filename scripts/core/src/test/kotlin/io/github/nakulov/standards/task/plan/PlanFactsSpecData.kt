package io.github.nakulov.standards.task.plan

import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.FileAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.Sync
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.task.git.BranchName

const val PLAN_ISSUE = 53
const val PLAN_SLUG = "commit-commands"
const val PLAN_BRANCH = "long/53-commit-commands"
const val PLAN_REMOTE_BRANCH = "origin/long/53-commit-commands"
const val PLAN_DEV = "origin/dev"
const val PLAN_PATH = "plans/commit-commands.md"
const val PLAN_PARTS_PATH = "/work/parts.md"
const val PLAN_WORKTREE = "/work/wt"
const val PLAN_TEXT = "# Команды коммита\n\n## Обзор\n"
const val PLAN_UNTITLED_TEXT = "## Обзор\n"
const val PLAN_ADD_MESSAGE = "Добавить план: Команды коммита"
const val PLAN_UPDATE_MESSAGE = "Обновить план: Команды коммита"
const val PLAN_ALREADY_GROOMED = "#53 уже в «Groomed»"
const val PLAN_NO_PLAN_TEXT = "нет plans/commit-commands.md — сначала напишите план"
const val PLAN_NO_TITLE_TEXT = "в plans/commit-commands.md нет строки «# название»"
const val PLAN_NO_PARTS_TEXT = "нет файла частей /work/parts.md"
const val PLAN_CLOSED_TEXT = "#53 закрыта"
const val PLAN_EPIC_TEXT = "#53 — эпик: план — на подзадачу"
const val PLAN_OPENED_TEXT = "ветка long/53-commit-commands открыта в /work/wt — выполнение начато, план правит " +
    "исполнитель"
const val PLAN_NOT_PUSHED_TEXT = "локальная long/53-commit-commands не отправлена в origin — отправьте её или удалите"
const val PLAN_AHEAD_TEXT = "локальная long/53-commit-commands впереди origin/long/53-commit-commands — " +
    "отправьте её: git push"
const val PLAN_DIVERGED_TEXT = "локальная long/53-commit-commands расходится с origin/long/53-commit-commands — " +
    "сведите вручную"

fun makePlanRequest(): PlanRequest {
    return PlanRequest(
        branch = BranchName(
            issue = PLAN_ISSUE,
            slug = PLAN_SLUG,
            long = true,
        ),
        partsPath = PLAN_PARTS_PATH,
    )
}

fun makeBacklogPlanTask(): TaskFacts {
    return makePlanTask(
        isOpen = true,
        isEpic = false,
        status = Status.BACKLOG,
    )
}

fun makeNewPlanBranch(): BranchFacts {
    return BranchFacts(
        name = PLAN_BRANCH,
        hasLocal = false,
        hasRemote = false,
    )
}

// Ветки нет, задача в Backlog: всё на месте.
fun makeNewPlanFacts(): PlanFacts {
    return makePlanFacts(
        task = makeBacklogPlanTask(),
        branch = makeNewPlanBranch(),
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

fun makeNoPlanFacts(): PlanFacts {
    return makePlanFacts(
        task = makeBacklogPlanTask(),
        branch = makeNewPlanBranch(),
        plan = null,
        parts = ISSUE_PARTS_PARTS,
    )
}

fun makeUntitledPlanFacts(): PlanFacts {
    return makePlanFacts(
        task = makeBacklogPlanTask(),
        branch = makeNewPlanBranch(),
        plan = PLAN_UNTITLED_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

fun makeNoPartsFacts(): PlanFacts {
    return makePlanFacts(
        task = makeBacklogPlanTask(),
        branch = makeNewPlanBranch(),
        plan = PLAN_TEXT,
        parts = null,
    )
}

fun makeUnknownSectionPlanFacts(): PlanFacts {
    return makePlanFacts(
        task = makeBacklogPlanTask(),
        branch = makeNewPlanBranch(),
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_UNKNOWN_PARTS,
    )
}

fun makeClosedPlanFacts(): PlanFacts {
    val task = makePlanTask(
        isOpen = false,
        isEpic = false,
        status = Status.BACKLOG,
    )
    return makePlanFacts(
        task = task,
        branch = makeNewPlanBranch(),
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

fun makeEpicPlanFacts(): PlanFacts {
    val task = makePlanTask(
        isOpen = true,
        isEpic = true,
        status = Status.BACKLOG,
    )
    return makePlanFacts(
        task = task,
        branch = makeNewPlanBranch(),
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

// Ветка открыта в копии: выполнение начато.
fun makeOpenedPlanFacts(): PlanFacts {
    val branch = BranchFacts(
        name = PLAN_BRANCH,
        hasLocal = true,
        hasRemote = true,
        sync = Sync.SAME,
        openedAt = PLAN_WORKTREE,
    )
    return makePlanFacts(
        task = makeBacklogPlanTask(),
        branch = branch,
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

fun makeNotPushedPlanFacts(): PlanFacts {
    val branch = BranchFacts(
        name = PLAN_BRANCH,
        hasLocal = true,
        hasRemote = false,
    )
    return makePlanFacts(
        task = makeBacklogPlanTask(),
        branch = branch,
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

fun makeSyncPlanFacts(sync: Sync): PlanFacts {
    return makePlanFacts(
        task = makeBacklogPlanTask(),
        branch = makeSyncPlanBranch(sync),
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

// Ветка в origin, локальная отстала, задача уже в Groomed — повтор плана.
fun makeBehindGroomedPlanFacts(): PlanFacts {
    val task = makePlanTask(
        isOpen = true,
        isEpic = false,
        status = Status.GROOMED,
    )
    return makePlanFacts(
        task = task,
        branch = makeSyncPlanBranch(Sync.BEHIND),
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

// Нет файла плана и задача закрыта: отказ по файлу идёт первым.
fun makeNoPlanClosedFacts(): PlanFacts {
    val task = makePlanTask(
        isOpen = false,
        isEpic = false,
        status = Status.BACKLOG,
    )
    return makePlanFacts(
        task = task,
        branch = makeNewPlanBranch(),
        plan = null,
        parts = ISSUE_PARTS_PARTS,
    )
}

// Задача закрыта и ветка открыта в копии: отказ по задаче идёт раньше отказа по ветке.
fun makeClosedOpenedPlanFacts(): PlanFacts {
    val task = makePlanTask(
        isOpen = false,
        isEpic = false,
        status = Status.BACKLOG,
    )
    val branch = BranchFacts(
        name = PLAN_BRANCH,
        hasLocal = true,
        hasRemote = true,
        sync = Sync.SAME,
        openedAt = PLAN_WORKTREE,
    )
    return makePlanFacts(
        task = task,
        branch = branch,
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

// Ветка только в origin, задача в Backlog.
fun makeRemoteOnlyPlanFacts(): PlanFacts {
    val branch = BranchFacts(
        name = PLAN_BRANCH,
        hasLocal = false,
        hasRemote = true,
    )
    return makePlanFacts(
        task = makeBacklogPlanTask(),
        branch = branch,
        plan = PLAN_TEXT,
        parts = ISSUE_PARTS_PARTS,
    )
}

fun makeRemoteOnlyPlanDecision(): Decision {
    val save = GitAction.SavePlan(
        branch = PLAN_BRANCH,
        slug = PLAN_SLUG,
        planPath = PLAN_PATH,
        base = PLAN_REMOTE_BRANCH,
        message = PLAN_UPDATE_MESSAGE,
        isMovingLocal = false,
    )
    val move = GitHubAction.MoveCard(issue = PLAN_ISSUE, status = Status.GROOMED)
    return Decision.Proceed(
        actions = listOf(
            save,
            makePlanBodyEdit(),
            makePlanFileDelete(),
            move,
        ),
    )
}

fun makePlanRefusal(text: String): Decision {
    return Decision.Refused(text = text)
}

fun makeNewPlanDecision(): Decision {
    val save = GitAction.SavePlan(
        branch = PLAN_BRANCH,
        slug = PLAN_SLUG,
        planPath = PLAN_PATH,
        base = PLAN_DEV,
        message = PLAN_ADD_MESSAGE,
        isMovingLocal = false,
    )
    val move = GitHubAction.MoveCard(issue = PLAN_ISSUE, status = Status.GROOMED)
    return Decision.Proceed(
        actions = listOf(
            save,
            makePlanBodyEdit(),
            makePlanFileDelete(),
            move,
        ),
    )
}

fun makeUpdatedPlanDecision(): Decision {
    val save = GitAction.SavePlan(
        branch = PLAN_BRANCH,
        slug = PLAN_SLUG,
        planPath = PLAN_PATH,
        base = PLAN_REMOTE_BRANCH,
        message = PLAN_UPDATE_MESSAGE,
        isMovingLocal = true,
    )
    return Decision.Proceed(
        actions = listOf(
            save,
            makePlanBodyEdit(),
            makePlanFileDelete(),
        ),
        notes = listOf(element = PLAN_ALREADY_GROOMED),
    )
}

private fun makePlanBodyEdit(): GitHubAction.EditIssueBody {
    return GitHubAction.EditIssueBody(issue = PLAN_ISSUE, body = ISSUE_PARTS_MERGED)
}

private fun makePlanFileDelete(): FileAction.DeleteFile {
    return FileAction.DeleteFile(path = PLAN_PATH)
}

private fun makeSyncPlanBranch(sync: Sync): BranchFacts {
    return BranchFacts(
        name = PLAN_BRANCH,
        hasLocal = true,
        hasRemote = true,
        sync = sync,
    )
}

private fun makePlanTask(
    isOpen: Boolean,
    isEpic: Boolean,
    status: Status,
): TaskFacts {
    return TaskFacts(
        number = PLAN_ISSUE,
        isOpen = isOpen,
        isEpic = isEpic,
        isResearch = false,
        openBlockers = emptyList(),
        status = status,
    )
}

private fun makePlanFacts(
    task: TaskFacts,
    branch: BranchFacts,
    plan: String?,
    parts: String?,
): PlanFacts {
    return PlanFacts(
        task = task,
        body = ISSUE_PARTS_BODY,
        branch = branch,
        plan = plan,
        parts = parts,
    )
}

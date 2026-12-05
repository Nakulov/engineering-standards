package io.github.nakulov.standards.task.pr

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.action.Decision
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.lifecycle.Status

const val PR_ISSUE = 208
const val PR_NUMBER = 318
const val PR_ROOT = "/repo/.worktrees/pr-core"
const val PR_MAIN_ROOT = "/repo"
const val PR_COMMON_DIR = "/repo/.git"
const val PR_DEV = "dev"
const val PR_BRANCH = "task/208-pr-core"
const val PR_LONG_BRANCH = "long/208-pr-core"
const val PR_BLOCK_BRANCH = "task/208-pr-core-pr1"
const val PR_ADDED_BASE = "origin/dev"
const val PR_BODY_PATH = "/work/pr.md"
const val PR_TITLE = "task pr работает по схеме ядра"
const val PR_CHECK = "./gradlew build"
const val PR_CHANGED_FILE = "README.md"
const val PR_PLAN_PATH = "plans/pr-core.md"
const val PR_PLAN_TEXT = "# task pr работает по схеме ядра\n\n**Цель:** решение pr в ядре\n"
const val PR_UNTITLED_PLAN_PATH = "plans/notes.md"
const val PR_UNTITLED_PLAN_TEXT = "Заметки без заголовка\n"
const val PR_DONE_FOLDER = "/repo/plans/done"
const val PR_ARCHIVE_MESSAGE = "Убрать план: task pr работает по схеме ядра; notes"
const val PR_TEXT = "Closes #\n\n## Что меняет PR\nКоманда `task pr`.\n\n## Проверки\n**Автоматически:**\n" +
    "**Вручную:**\n- [ ] Нет.\n"
const val PR_CLOSES_BODY = "Closes #208\n\n## Что меняет PR\nКоманда `task pr`.\n\n## Проверки\n" +
    "**Автоматически:**\n- `./gradlew build` — прошла\n**Вручную:**\n- [ ] Нет.\n"
const val PR_PART_OF_BODY = "Part of #208\n\n## Что меняет PR\nКоманда `task pr`.\n\n## Проверки\n" +
    "**Автоматически:** нет\n**Вручную:**\n- [ ] Нет.\n"
const val PR_BLOCK_BODY = "Part of #208\n\n## Что меняет PR\nКоманда `task pr`.\n\n## Проверки\n" +
    "**Автоматически:**\n- `./gradlew build` — прошла\n**Вручную:**\n- [ ] Нет.\n"
const val PR_NO_AUTOMATIC_TEXT = "## Что меняет PR\nКоманда `task pr`.\n"
const val PR_NOT_TASK_TEXT = "dev — не ветка задачи: task pr запускается из task/<N>-…"
const val PR_LONG_TEXT = "из long-ветки PR в dev открывает task final 208"
const val PR_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
const val PR_NO_BODY_TEXT = "нет файла /work/pr.md — сначала запишите текст PR по шаблону"
const val PR_MERGED_TEXT = "PR #318 уже слит — task done"
const val PR_NO_AUTOMATIC_REFUSAL = "в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR"
const val PR_NO_PULL_REQUEST_TEXT = "у ветки task/208-pr-core нет PR — сначала task pr --title … --body-file …"
const val PR_NOT_LAST_NOTE = "#208 — PR не последний (Part of), статус остаётся"

fun makeDevPrWorkspace(): Workspace {
    return makeBranchPrWorkspace(
        branch = PR_DEV,
        isClean = true,
        changes = emptyList(),
    )
}

fun makeLongPrWorkspace(): Workspace {
    return makeBranchPrWorkspace(
        branch = PR_LONG_BRANCH,
        isClean = true,
        changes = emptyList(),
    )
}

fun makeTaskPrWorkspace(): Workspace {
    return makeBranchPrWorkspace(
        branch = PR_BRANCH,
        isClean = true,
        changes = emptyList(),
    )
}

fun makeDirtyPrWorkspace(): Workspace {
    return makeBranchPrWorkspace(
        branch = PR_BRANCH,
        isClean = false,
        changes = listOf(element = PR_CHANGED_FILE),
    )
}

fun makeBlockPrWorkspace(): Workspace {
    return makeBranchPrWorkspace(
        branch = PR_BLOCK_BRANCH,
        isClean = true,
        changes = emptyList(),
    )
}

fun makeNoBasePrBranch(): BranchFacts {
    return BranchFacts(
        name = PR_BRANCH,
        hasLocal = true,
        hasRemote = false,
    )
}

fun makeBlockPrBranch(): BranchFacts {
    return BranchFacts(
        name = PR_BLOCK_BRANCH,
        hasLocal = true,
        hasRemote = true,
        base = PR_LONG_BRANCH,
    )
}

// Планы ветки — только файлы прямо в plans/: архив и код не читаются.
fun makeAddedPrPaths(): List<String> {
    return listOf(
        PR_PLAN_PATH,
        "plans/done/old.md",
        PR_UNTITLED_PLAN_PATH,
        "scripts/core/src/main/kotlin/Pr.kt",
    )
}

fun makeOpenPrPullRequest(): PullRequestFacts {
    return makePrPullRequest(isMerged = false, isClosingIssue = true)
}

fun makePartOfPrPullRequest(): PullRequestFacts {
    return makePrPullRequest(isMerged = false, isClosingIssue = false)
}

fun makeMergedPrPullRequest(): PullRequestFacts {
    return makePrPullRequest(isMerged = true, isClosingIssue = true)
}

fun makePrTask(): TaskFacts {
    return TaskFacts(
        number = PR_ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.IN_PROGRESS,
    )
}

fun makePrPublishRequest(): PrRequest {
    return PrRequest.Publish(
        title = PR_TITLE,
        bodyPath = PR_BODY_PATH,
        checks = listOf(element = PR_CHECK),
        isPart = false,
    )
}

fun makePartPrRequest(): PrRequest {
    return PrRequest.Publish(
        title = PR_TITLE,
        bodyPath = PR_BODY_PATH,
        checks = emptyList(),
        isPart = true,
    )
}

fun makeReadyPrRequest(): PrRequest {
    return PrRequest.Ready
}

fun makeDevPrFacts(): PrFacts {
    return PrFacts(workspace = makeDevPrWorkspace())
}

fun makeLongPrFacts(): PrFacts {
    return PrFacts(workspace = makeLongPrWorkspace())
}

fun makeFirstPrFacts(): PrFacts {
    return PrFacts(
        workspace = makeTaskPrWorkspace(),
        plans = makePrPlans(),
        base = PR_DEV,
        body = PR_TEXT,
    )
}

fun makePartPrFacts(): PrFacts {
    return PrFacts(
        workspace = makeTaskPrWorkspace(),
        pullRequest = makeOpenPrPullRequest(),
        base = PR_DEV,
        body = PR_TEXT,
    )
}

fun makeRepeatPrFacts(): PrFacts {
    return PrFacts(
        workspace = makeTaskPrWorkspace(),
        plans = makePrPlans(),
        pullRequest = makeOpenPrPullRequest(),
        base = PR_DEV,
        body = PR_TEXT,
    )
}

fun makeBlockPrFacts(): PrFacts {
    return PrFacts(
        workspace = makeBlockPrWorkspace(),
        base = PR_LONG_BRANCH,
        body = PR_TEXT,
    )
}

fun makeDirtyPrFacts(): PrFacts {
    return PrFacts(
        workspace = makeDirtyPrWorkspace(),
        base = PR_DEV,
        body = PR_TEXT,
    )
}

fun makeNoBodyPrFacts(): PrFacts {
    return PrFacts(workspace = makeTaskPrWorkspace(), base = PR_DEV)
}

fun makeMergedPrFacts(): PrFacts {
    return PrFacts(
        workspace = makeTaskPrWorkspace(),
        pullRequest = makeMergedPrPullRequest(),
        base = PR_DEV,
        body = PR_TEXT,
    )
}

fun makeDirtyMergedPrFacts(): PrFacts {
    return PrFacts(
        workspace = makeDirtyPrWorkspace(),
        pullRequest = makeMergedPrPullRequest(),
        base = PR_DEV,
        body = PR_TEXT,
    )
}

fun makeNoAutomaticPrFacts(): PrFacts {
    return PrFacts(
        workspace = makeTaskPrWorkspace(),
        base = PR_DEV,
        body = PR_NO_AUTOMATIC_TEXT,
    )
}

fun makeReadyNoPullRequestFacts(): PrFacts {
    return PrFacts(workspace = makeTaskPrWorkspace())
}

fun makeReadyMergedFacts(): PrFacts {
    return PrFacts(
        workspace = makeTaskPrWorkspace(),
        pullRequest = makeMergedPrPullRequest(),
        task = makePrTask(),
    )
}

fun makeReadyClosingFacts(): PrFacts {
    return PrFacts(
        workspace = makeTaskPrWorkspace(),
        pullRequest = makeOpenPrPullRequest(),
        task = makePrTask(),
    )
}

fun makeReadyPartOfFacts(): PrFacts {
    return PrFacts(
        workspace = makeTaskPrWorkspace(),
        pullRequest = makePartOfPrPullRequest(),
        task = makePrTask(),
    )
}

fun makeReadyDirtyFacts(): PrFacts {
    return PrFacts(
        workspace = makeDirtyPrWorkspace(),
        pullRequest = makeOpenPrPullRequest(),
        task = makePrTask(),
    )
}

fun makePrRefusal(text: String): Decision {
    return Decision.Refused(text = text)
}

// Первый PR в dev с Closes: план убран, проверка, отправка, новый черновик.
fun makeFirstPrDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            makePrArchive(),
            CheckAction.RunCheck(command = PR_CHECK),
            GitAction.PushBranch(branch = PR_BRANCH),
            PullRequestAction.CreatePullRequest(
                base = PR_DEV,
                head = PR_BRANCH,
                title = PR_TITLE,
                body = PR_CLOSES_BODY,
            ),
        ),
    )
}

// Повтор в dev с Closes при открытом PR: план убран, проверка, отправка, PR обновлён.
fun makeRepeatPrDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            makePrArchive(),
            CheckAction.RunCheck(command = PR_CHECK),
            GitAction.PushBranch(branch = PR_BRANCH),
            PullRequestAction.UpdatePullRequest(
                number = PR_NUMBER,
                head = PR_BRANCH,
                title = PR_TITLE,
                body = PR_CLOSES_BODY,
            ),
        ),
    )
}

// Повтор с --part без проверок: план не трогается, открытый PR обновляется.
fun makePartPrDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            GitAction.PushBranch(branch = PR_BRANCH),
            PullRequestAction.UpdatePullRequest(
                number = PR_NUMBER,
                head = PR_BRANCH,
                title = PR_TITLE,
                body = PR_PART_OF_BODY,
            ),
        ),
    )
}

// Ветка от long-ветки: PR в неё, Part of, план не трогается.
fun makeBlockPrDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            CheckAction.RunCheck(command = PR_CHECK),
            GitAction.PushBranch(branch = PR_BLOCK_BRANCH),
            PullRequestAction.CreatePullRequest(
                base = PR_LONG_BRANCH,
                head = PR_BLOCK_BRANCH,
                title = PR_TITLE,
                body = PR_BLOCK_BODY,
            ),
        ),
    )
}

fun makeReadyClosingDecision(): Decision {
    return Decision.Proceed(
        actions = listOf<Action>(
            PullRequestAction.MarkPullRequestReady(number = PR_NUMBER, head = PR_BRANCH),
            GitHubAction.MoveCard(issue = PR_ISSUE, status = Status.IN_REVIEW),
        ),
    )
}

fun makeReadyPartOfDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(element = PullRequestAction.MarkPullRequestReady(number = PR_NUMBER, head = PR_BRANCH)),
        notes = listOf(element = PR_NOT_LAST_NOTE),
    )
}

fun makePrPlans(): List<PlanFile> {
    return listOf(
        PlanFile(path = PR_PLAN_PATH, text = PR_PLAN_TEXT),
        PlanFile(path = PR_UNTITLED_PLAN_PATH, text = PR_UNTITLED_PLAN_TEXT),
    )
}

private fun makePrArchive(): GitAction.ArchivePlans {
    return GitAction.ArchivePlans(
        paths = listOf(PR_PLAN_PATH, PR_UNTITLED_PLAN_PATH),
        doneFolder = PR_DONE_FOLDER,
        message = PR_ARCHIVE_MESSAGE,
    )
}

private fun makeBranchPrWorkspace(
    branch: String,
    isClean: Boolean,
    changes: List<String>,
): Workspace {
    return Workspace(
        root = PR_ROOT,
        mainRoot = PR_MAIN_ROOT,
        commonDir = PR_COMMON_DIR,
        isWorktree = true,
        isClean = isClean,
        changes = changes,
        currentBranch = branch,
        worktrees = listOf(PR_MAIN_ROOT, PR_ROOT),
    )
}

private fun makePrPullRequest(isMerged: Boolean, isClosingIssue: Boolean): PullRequestFacts {
    return PullRequestFacts(
        number = PR_NUMBER,
        isMerged = isMerged,
        isClosingIssue = isClosingIssue,
    )
}

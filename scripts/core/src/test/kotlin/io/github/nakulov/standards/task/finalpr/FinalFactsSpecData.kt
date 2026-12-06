package io.github.nakulov.standards.task.finalpr

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.BranchAction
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
import io.github.nakulov.standards.task.pr.PlanFile

const val FINAL_ISSUE = 13
const val FINAL_ROOT = "/repo/.worktrees/big"
const val FINAL_MAIN_ROOT = "/repo"
const val FINAL_COMMON_DIR = "/repo/.git"
const val FINAL_DEV = "dev"
const val FINAL_LONG = "long/13-big"
const val FINAL_LONG_REF = "origin/long/13-big"
const val FINAL_BRANCH = "task/13-final"
const val FINAL_REMOTE_BRANCH = "origin/task/13-final"
const val FINAL_ADDED_BASE = "origin/dev"
const val FINAL_BODY_PATH = "/work/final.md"
const val FINAL_TITLE = "Итоговый PR"
const val FINAL_CHECK = "./gradlew build"
const val FINAL_PR_NUMBER = 321
const val FINAL_PLAN_PATH = "plans/big.md"
const val FINAL_PLAN_TEXT = "# Большая задача\n"
const val FINAL_TEXT = "Closes #\n\n## Проверки\n**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"

fun makeLongWorkspace(): Workspace {
    return makeFinalWorkspace(branch = FINAL_LONG, isClean = true)
}

fun makeFinalWorkspaceOnFinal(): Workspace {
    return makeFinalWorkspace(branch = FINAL_BRANCH, isClean = true)
}

fun makeFinalTask(): TaskFacts {
    return TaskFacts(
        number = FINAL_ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.IN_PROGRESS,
    )
}

fun makeFinalLongBranch(): BranchFacts {
    return BranchFacts(name = FINAL_LONG, hasLocal = true, hasRemote = true)
}

fun makeNewFinalBranch(): BranchFacts {
    return BranchFacts(name = FINAL_BRANCH, hasLocal = false, hasRemote = false)
}

fun makeLocalFinalBranch(): BranchFacts {
    return BranchFacts(name = FINAL_BRANCH, hasLocal = true, hasRemote = true)
}

fun makeRemoteFinalBranch(): BranchFacts {
    return BranchFacts(name = FINAL_BRANCH, hasLocal = false, hasRemote = true)
}

fun makeOpenFinalPullRequest(): PullRequestFacts {
    return PullRequestFacts(number = FINAL_PR_NUMBER, isMerged = false, isClosingIssue = true)
}

fun makeFinalPlan(): PlanFile {
    return PlanFile(path = FINAL_PLAN_PATH, text = FINAL_PLAN_TEXT)
}

// Первый запуск из long: final ещё нет, план — в long, файл PR есть.
fun makeFirstFinalFacts(): FinalFacts {
    return FinalFacts(
        workspace = makeLongWorkspace(),
        longBranch = makeFinalLongBranch(),
        finalBranch = makeNewFinalBranch(),
        task = makeFinalTask(),
        plans = listOf(makeFinalPlan()),
        body = FINAL_TEXT,
    )
}

// Повтор из final: план первый запуск уже убрал, PR открыт.
fun makeRepeatFinalFacts(): FinalFacts {
    return FinalFacts(
        workspace = makeFinalWorkspaceOnFinal(),
        longBranch = makeFinalLongBranch(),
        finalBranch = makeLocalFinalBranch(),
        pullRequest = makeOpenFinalPullRequest(),
        task = makeFinalTask(),
        body = FINAL_TEXT,
    )
}

private fun makeFinalWorkspace(branch: String, isClean: Boolean): Workspace {
    return Workspace(
        root = FINAL_ROOT,
        mainRoot = FINAL_MAIN_ROOT,
        commonDir = FINAL_COMMON_DIR,
        isWorktree = false,
        isClean = isClean,
        changes = emptyList(),
        currentBranch = branch,
        worktrees = listOf(element = FINAL_ROOT),
    )
}

const val FINAL_BODY = "Closes #13\n\n## Проверки\n**Автоматически:**\n- `./gradlew build` — прошла\n" +
    "**Вручную:**\n- [ ] Нет.\n"
const val FINAL_DONE_FOLDER = "/repo/plans/done"
const val FINAL_ARCHIVE_MESSAGE = "Убрать план: Большая задача"
const val FINAL_WRONG_BRANCH_DEV = "task final 13 запускается из long/13-… или task/13-final, сейчас «dev»"
const val FINAL_WRONG_BRANCH_DETACHED = "task final 13 запускается из long/13-… или task/13-final, " +
    "сейчас «HEAD отсоединён»"
const val FINAL_WRONG_BRANCH_OTHER_LONG = "task final 13 запускается из long/13-… или task/13-final, " +
    "сейчас «long/14-other»"
const val FINAL_WRONG_BRANCH_TASK = "task final 13 запускается из long/13-… или task/13-final, " +
    "сейчас «task/13-big»"
const val FINAL_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
const val FINAL_NO_LONG_TEXT = "у задачи #13 нет long-ветки — итоговый PR не из чего собрать"
const val FINAL_MERGED_TEXT = "PR #321 уже слит — task done"
const val FINAL_NO_BODY_TEXT = "нет файла /work/final.md — сначала запишите текст PR по шаблону"
const val FINAL_NO_AUTOMATIC_TEXT = "## Проверки\n**Вручную:**\n- [ ] Нет.\n"
const val FINAL_NO_AUTOMATIC_REFUSAL = "в тексте PR нет строки «**Автоматически:**» — пишите тело по шаблону PR"

fun makeFinalRefusal(text: String): Decision {
    return Decision.Refused(text = text)
}

fun makeOtherBranchFinalFacts(branch: String): FinalFacts {
    return FinalFacts(workspace = makeFinalWorkspace(branch = branch, isClean = true))
}

fun makeDirtyFinalFacts(): FinalFacts {
    return makeFirstFinalFacts().copy(workspace = makeFinalWorkspace(branch = FINAL_LONG, isClean = false))
}

fun makeMergedFinalFacts(): FinalFacts {
    return makeRepeatFinalFacts().copy(
        pullRequest = makeOpenFinalPullRequest().copy(isMerged = true),
    )
}

fun makeNoBodyFinalFacts(): FinalFacts {
    return makeFirstFinalFacts().copy(body = null)
}

fun makeNoAutomaticFinalFacts(): FinalFacts {
    return makeFirstFinalFacts().copy(body = FINAL_NO_AUTOMATIC_TEXT)
}

fun makeRemoteSwitchFinalFacts(): FinalFacts {
    return makeFirstFinalFacts().copy(
        finalBranch = makeRemoteFinalBranch(),
        pullRequest = makeOpenFinalPullRequest(),
        plans = emptyList(),
    )
}

fun makeLocalSwitchFinalFacts(): FinalFacts {
    return makeRepeatFinalFacts().copy(workspace = makeLongWorkspace())
}

// Первый запуск: ветка создаётся от origin/long и сразу на неё; план убран первым.
fun makeFirstFinalDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.CreateBranch(branch = FINAL_BRANCH, base = FINAL_LONG_REF),
            makeFinalArchive(),
            makeFinalCheck(),
            makeFinalPush(),
            PullRequestAction.CreatePullRequest(
                base = FINAL_DEV,
                head = FINAL_BRANCH,
                title = FINAL_TITLE,
                body = FINAL_BODY,
                isDraft = false,
            ),
            makeFinalMove(),
        ),
    )
}

// Повтор из final: уже на ней — только слияние; PR обновляется.
fun makeRepeatFinalDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            makeFinalMerge(),
            makeFinalCheck(),
            makeFinalPush(),
            makeFinalUpdate(),
            makeFinalMove(),
        ),
    )
}

// Повтор из long при локальной final: переключение, затем слияние.
fun makeLocalSwitchFinalDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.SwitchBranch(branch = FINAL_BRANCH),
            makeFinalMerge(),
            makeFinalCheck(),
            makeFinalPush(),
            makeFinalUpdate(),
            makeFinalMove(),
        ),
    )
}

// Final только в origin: тот же SwitchBranch заводит локальную с отслеживанием.
fun makeRemoteSwitchFinalDecision(): Decision {
    return Decision.Proceed(
        actions = listOf(
            BranchAction.SwitchBranch(branch = FINAL_BRANCH),
            makeFinalMerge(),
            makeFinalCheck(),
            makeFinalPush(),
            makeFinalUpdate(),
            makeFinalMove(),
        ),
    )
}

private fun makeFinalArchive(): Action {
    return GitAction.ArchivePlans(
        paths = listOf(FINAL_PLAN_PATH),
        doneFolder = FINAL_DONE_FOLDER,
        message = FINAL_ARCHIVE_MESSAGE,
    )
}

private fun makeFinalMerge(): Action {
    return BranchAction.MergeInto(branch = FINAL_BRANCH, ref = FINAL_LONG_REF)
}

private fun makeFinalCheck(): Action {
    return CheckAction.RunCheck(command = FINAL_CHECK)
}

private fun makeFinalPush(): Action {
    return GitAction.PushBranch(branch = FINAL_BRANCH)
}

private fun makeFinalUpdate(): Action {
    return PullRequestAction.UpdatePullRequest(
        number = FINAL_PR_NUMBER,
        head = FINAL_BRANCH,
        title = FINAL_TITLE,
        body = FINAL_BODY,
    )
}

private fun makeFinalMove(): Action {
    return GitHubAction.MoveCard(issue = FINAL_ISSUE, status = Status.IN_REVIEW)
}

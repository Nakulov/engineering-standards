package io.github.nakulov.standards.task.finalpr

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

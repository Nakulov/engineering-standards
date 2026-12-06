package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.BranchAction
import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.lifecycle.Status

const val FINAL_COMMAND_ISSUE = 13
const val FINAL_COMMAND_LONG = "long/13-big"
const val FINAL_COMMAND_LONG_REF = "origin/long/13-big"
const val FINAL_COMMAND_BRANCH = "task/13-final"
const val FINAL_COMMAND_ADDED_BASE = "origin/dev"
const val FINAL_COMMAND_BODY_PATH = "/work/final.md"
const val FINAL_COMMAND_RELATIVE_BODY = "final.md"
const val FINAL_COMMAND_TITLE = "Итоговый PR"
const val FINAL_COMMAND_CHECK = "./gradlew build"
const val FINAL_COMMAND_TEXT = "Closes #\n\n## Проверки\n**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"
const val FINAL_COMMAND_BODY = "Closes #13\n\n## Проверки\n**Автоматически:**\n- `./gradlew build` — прошла\n" +
    "**Вручную:**\n- [ ] Нет.\n"
const val FINAL_COMMAND_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
const val FINAL_COMMAND_CREATE_REPORT = "ветка task/13-final от origin/long/13-big"
const val FINAL_COMMAND_CHECK_REPORT = "проверка «./gradlew build» — прошла"
const val FINAL_COMMAND_PUSH_REPORT = "task/13-final отправлена в origin"
const val FINAL_COMMAND_PR_REPORT = "PR из task/13-final в dev открыт"
const val FINAL_COMMAND_URL = "https://github.com/owner/repo/pull/321"
const val FINAL_COMMAND_MOVE_REPORT = "#13 → In review"

fun makeDirtyFinalCommandWorkspace(): Workspace {
    return makeFinalCommandWorkspace(isClean = false, changes = listOf(element = "README.md"))
}

fun makeCleanFinalCommandWorkspace(): Workspace {
    return makeFinalCommandWorkspace(isClean = true, changes = emptyList())
}

fun makeFinalCommandLong(): BranchFacts {
    return BranchFacts(name = FINAL_COMMAND_LONG, hasLocal = true, hasRemote = true)
}

fun makeFinalCommandBranch(): BranchFacts {
    return BranchFacts(name = FINAL_COMMAND_BRANCH, hasLocal = false, hasRemote = false)
}

fun makeFinalCommandTask(): TaskFacts {
    return TaskFacts(
        number = FINAL_COMMAND_ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.IN_PROGRESS,
    )
}

fun makeFinalCommandArgs(): List<String> {
    return listOf(
        "13",
        "--title",
        FINAL_COMMAND_TITLE,
        "--body-file",
        FINAL_COMMAND_BODY_PATH,
        "--check",
        FINAL_COMMAND_CHECK,
    )
}

// Файл PR от папки -C (COMMAND_DIRECTORY): тот же /work/final.md.
fun makeRelativeFinalCommandArgs(): List<String> {
    return listOf(
        "13",
        "--title",
        FINAL_COMMAND_TITLE,
        "--body-file",
        FINAL_COMMAND_RELATIVE_BODY,
        "--check",
        FINAL_COMMAND_CHECK,
    )
}

fun makeNoFinalCommandArgs(): List<String> {
    return emptyList()
}

fun makeNoTitleFinalCommandArgs(): List<String> {
    return listOf("13", "--body-file", FINAL_COMMAND_BODY_PATH)
}

fun makeNoBodyFinalCommandArgs(): List<String> {
    return listOf("13", "--title", FINAL_COMMAND_TITLE)
}

fun makeBlankTitleFinalCommandArgs(): List<String> {
    return listOf(
        "13",
        "--title",
        " ",
        "--body-file",
        FINAL_COMMAND_BODY_PATH,
    )
}

fun makeWordIssueFinalCommandArgs(): List<String> {
    return listOf(
        "abc",
        "--title",
        FINAL_COMMAND_TITLE,
        "--body-file",
        FINAL_COMMAND_BODY_PATH,
    )
}

fun makeExtraFinalCommandArgs(): List<String> {
    return listOf(
        "13",
        "extra",
        "--title",
        FINAL_COMMAND_TITLE,
        "--body-file",
        FINAL_COMMAND_BODY_PATH,
    )
}

fun makeFinalCommandCreate(): Action {
    return BranchAction.CreateBranch(branch = FINAL_COMMAND_BRANCH, base = FINAL_COMMAND_LONG_REF)
}

fun makeFinalCommandCheck(): Action {
    return CheckAction.RunCheck(command = FINAL_COMMAND_CHECK)
}

fun makeFinalCommandPush(): Action {
    return GitAction.PushBranch(branch = FINAL_COMMAND_BRANCH)
}

fun makeFinalCommandPullRequest(): Action {
    return PullRequestAction.CreatePullRequest(
        base = "dev",
        head = FINAL_COMMAND_BRANCH,
        title = FINAL_COMMAND_TITLE,
        body = FINAL_COMMAND_BODY,
        isDraft = false,
    )
}

fun makeFinalCommandMove(): Action {
    return GitHubAction.MoveCard(issue = FINAL_COMMAND_ISSUE, status = Status.IN_REVIEW)
}

private fun makeFinalCommandWorkspace(isClean: Boolean, changes: List<String>): Workspace {
    return Workspace(
        root = COMMAND_DIRECTORY,
        mainRoot = COMMAND_DIRECTORY,
        commonDir = "/work/.git",
        isWorktree = false,
        isClean = isClean,
        changes = changes,
        currentBranch = FINAL_COMMAND_LONG,
        worktrees = listOf(element = COMMAND_DIRECTORY),
    )
}

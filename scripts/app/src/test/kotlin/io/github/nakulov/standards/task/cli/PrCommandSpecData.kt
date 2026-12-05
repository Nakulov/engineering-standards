package io.github.nakulov.standards.task.cli

import io.github.nakulov.standards.action.Action
import io.github.nakulov.standards.action.CheckAction
import io.github.nakulov.standards.action.GitAction
import io.github.nakulov.standards.action.GitHubAction
import io.github.nakulov.standards.action.GitHubAction.PullRequestAction
import io.github.nakulov.standards.fact.BranchFacts
import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.fact.Workspace
import io.github.nakulov.standards.lifecycle.Status

const val PR_COMMAND_BRANCH = "task/208-pr-core"
const val PR_COMMAND_ADDED_BASE = "origin/dev"
const val PR_COMMAND_BODY_PATH = "/work/pr.md"
const val PR_COMMAND_RELATIVE_BODY = "pr.md"
const val PR_COMMAND_TITLE = "task pr работает по схеме ядра"
const val PR_COMMAND_CHECK = "./gradlew build"
const val PR_COMMAND_TEXT = "Closes #\n\n## Проверки\n**Автоматически:**\n**Вручную:**\n- [ ] Нет.\n"
const val PR_COMMAND_BODY = "Closes #208\n\n## Проверки\n**Автоматически:**\n- `./gradlew build` — прошла\n" +
    "**Вручную:**\n- [ ] Нет.\n"
const val PR_COMMAND_DIRTY_TEXT = "в рабочей папке незакоммиченные изменения — закоммитьте или уберите их"
const val PR_COMMAND_NO_PULL_REQUEST_TEXT = "у ветки task/208-pr-core нет PR — сначала task pr --title … " +
    "--body-file …"
const val PR_COMMAND_CHECK_REPORT = "проверка «./gradlew build» — прошла"
const val PR_COMMAND_PUSH_REPORT = "task/208-pr-core отправлена в origin"
const val PR_COMMAND_CREATE_REPORT = "PR (черновик) из task/208-pr-core в dev открыт"
const val PR_COMMAND_URL = "https://github.com/owner/repo/pull/318"
const val PR_COMMAND_ISSUE = 208
const val PR_COMMAND_NUMBER = 318
const val PR_COMMAND_READY_REPORT = "PR #318 готов к ревью"
const val PR_COMMAND_MOVE_REPORT = "#208 → In review"

fun makeDirtyPrCommandWorkspace(): Workspace {
    return makePrCommandWorkspace(isClean = false, changes = listOf(element = "README.md"))
}

fun makeCleanPrCommandWorkspace(): Workspace {
    return makePrCommandWorkspace(isClean = true, changes = emptyList())
}

fun makePrCommandBranch(): BranchFacts {
    return BranchFacts(
        name = PR_COMMAND_BRANCH,
        hasLocal = true,
        hasRemote = false,
    )
}

fun makePrCommandArgs(): List<String> {
    return listOf(
        "--title",
        PR_COMMAND_TITLE,
        "--body-file",
        PR_COMMAND_BODY_PATH,
        "--check",
        PR_COMMAND_CHECK,
    )
}

// Файл PR от папки -C (COMMAND_DIRECTORY): тот же /work/pr.md.
fun makeRelativePrCommandArgs(): List<String> {
    return listOf(
        "--title",
        PR_COMMAND_TITLE,
        "--body-file",
        PR_COMMAND_RELATIVE_BODY,
        "--check",
        PR_COMMAND_CHECK,
    )
}

fun makePartPrCommandArgs(): List<String> {
    return listOf(
        "--title",
        PR_COMMAND_TITLE,
        "--body-file",
        PR_COMMAND_BODY_PATH,
        "--part",
    )
}

fun makeReadyPrCommandArgs(): List<String> {
    return listOf(element = "--ready")
}

fun makeNoPrCommandArgs(): List<String> {
    return emptyList()
}

fun makeNoBodyPrCommandArgs(): List<String> {
    return listOf("--title", PR_COMMAND_TITLE)
}

fun makeBlankTitlePrCommandArgs(): List<String> {
    return listOf(
        "--title",
        " ",
        "--body-file",
        PR_COMMAND_BODY_PATH,
    )
}

fun makeReadyWithPartPrCommandArgs(): List<String> {
    return listOf("--ready", "--part")
}

fun makeReadyWithTitlePrCommandArgs(): List<String> {
    return listOf(
        "--ready",
        "--title",
        PR_COMMAND_TITLE,
    )
}

fun makeExtraPrCommandArgs(): List<String> {
    return listOf(
        "--title",
        PR_COMMAND_TITLE,
        "--body-file",
        PR_COMMAND_BODY_PATH,
        "extra",
    )
}

fun makePrCommandCheck(): Action {
    return CheckAction.RunCheck(command = PR_COMMAND_CHECK)
}

fun makePrCommandPush(): Action {
    return GitAction.PushBranch(branch = PR_COMMAND_BRANCH)
}

fun makePrCommandCreate(): Action {
    return PullRequestAction.CreatePullRequest(
        base = "dev",
        head = PR_COMMAND_BRANCH,
        title = PR_COMMAND_TITLE,
        body = PR_COMMAND_BODY,
    )
}

fun makeOpenPrCommandPullRequest(): PullRequestFacts {
    return PullRequestFacts(
        number = PR_COMMAND_NUMBER,
        isMerged = false,
        isClosingIssue = true,
    )
}

fun makePrCommandTask(): TaskFacts {
    return TaskFacts(
        number = PR_COMMAND_ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.IN_PROGRESS,
    )
}

fun makePrCommandReady(): Action {
    return PullRequestAction.MarkPullRequestReady(number = PR_COMMAND_NUMBER, head = PR_COMMAND_BRANCH)
}

fun makePrCommandMove(): Action {
    return GitHubAction.MoveCard(issue = PR_COMMAND_ISSUE, status = Status.IN_REVIEW)
}

private fun makePrCommandWorkspace(isClean: Boolean, changes: List<String>): Workspace {
    return Workspace(
        root = COMMAND_DIRECTORY,
        mainRoot = COMMAND_DIRECTORY,
        commonDir = "/work/.git",
        isWorktree = false,
        isClean = isClean,
        changes = changes,
        currentBranch = PR_COMMAND_BRANCH,
        worktrees = listOf(element = COMMAND_DIRECTORY),
    )
}

package io.github.nakulov.standards.task.fact

import io.github.nakulov.standards.fact.PullRequestFacts
import io.github.nakulov.standards.fact.TaskFacts
import io.github.nakulov.standards.lifecycle.Status
import io.github.nakulov.standards.setup.EnvironmentFacts
import io.github.nakulov.standards.task.board.BoardItem
import io.github.nakulov.standards.task.github.IssueInfo
import io.github.nakulov.standards.task.github.PullRequest

const val ISSUE = 186
const val BLOCKER = 164
const val NODE_ID = "I_186"
const val PULL_REQUEST = 210
const val IN_PROGRESS = "In progress"
const val DONE = "Done"
const val GROOMED = "Groomed"
const val NON_STANDARD_STATUS = "Ready"
const val STANDARD_STATUSES = "Backlog, Groomed, In progress, In review, Done"
const val NON_STANDARD_STATUS_MESSAGE = "на доске у #186 статус «Ready» — статусы по стандарту: $STANDARD_STATUSES"
const val EMPTY_STATUS_MESSAGE = "на доске у #186 статус «» — статусы по стандарту: $STANDARD_STATUSES"
const val NOT_ON_BOARD_MESSAGE = "#186 не на доске — добавьте её на доску проекта"
const val GH_FAILURE_MESSAGE = "GraphQL: Could not resolve to an issue or pull request with the number of 186."
const val CLOSES_LINK = "Closes #186"
const val PART_OF_LINK = "Part of #186"
const val GITHUB_FACTS_BODY = "## Проблема\nТекст.\n"

fun makeOpenTaskInfo(): IssueInfo {
    return IssueInfo(
        number = ISSUE,
        open = true,
        type = "type:task",
        openBlockers = listOf(BLOCKER),
    )
}

fun makeClosedEpicInfo(): IssueInfo {
    return IssueInfo(
        number = ISSUE,
        open = false,
        type = "type:epic",
        openBlockers = emptyList(),
    )
}

fun makeOpenResearchInfo(): IssueInfo {
    return IssueInfo(
        number = ISSUE,
        open = true,
        type = "type:research",
        openBlockers = emptyList(),
    )
}

fun makeOpenTaskFacts(): TaskFacts {
    return TaskFacts(
        number = ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = false,
        openBlockers = listOf(BLOCKER),
        status = Status.IN_PROGRESS,
    )
}

fun makeClosedEpicFacts(): TaskFacts {
    return TaskFacts(
        number = ISSUE,
        isOpen = false,
        isEpic = true,
        isResearch = false,
        openBlockers = emptyList(),
        status = Status.DONE,
    )
}

fun makeOpenResearchFacts(): TaskFacts {
    return TaskFacts(
        number = ISSUE,
        isOpen = true,
        isEpic = false,
        isResearch = true,
        openBlockers = emptyList(),
        status = Status.GROOMED,
    )
}

fun makeBoardItem(status: String): BoardItem {
    return BoardItem(
        id = "PVTI_186",
        projectId = "PVT_10",
        fieldId = "PVTSSF_status",
        status = status,
        options = emptyMap(),
    )
}

fun makeMergedPullRequest(): PullRequest {
    return PullRequest(number = PULL_REQUEST, merged = true)
}

fun makeOpenPullRequest(): PullRequest {
    return PullRequest(number = PULL_REQUEST, merged = false)
}

fun makeMergedClosingPullRequestFacts(): PullRequestFacts {
    return makePullRequestFacts(isMerged = true, isClosingIssue = true)
}

fun makeOpenClosingPullRequestFacts(): PullRequestFacts {
    return makePullRequestFacts(isMerged = false, isClosingIssue = true)
}

fun makeMergedPartOfPullRequestFacts(): PullRequestFacts {
    return makePullRequestFacts(isMerged = true, isClosingIssue = false)
}

fun makeOpenPartOfPullRequestFacts(): PullRequestFacts {
    return makePullRequestFacts(isMerged = false, isClosingIssue = false)
}

private fun makePullRequestFacts(isMerged: Boolean, isClosingIssue: Boolean): PullRequestFacts {
    return PullRequestFacts(
        number = PULL_REQUEST,
        isMerged = isMerged,
        isClosingIssue = isClosingIssue,
    )
}

const val ADMIN = """{"permissions":{"admin":true}}"""
const val NOT_ADMIN = """{"permissions":{"admin":false}}"""
const val NO_PERMISSIONS = "{}"

// Ответы gh api user --include: заголовки, пустая строка, тело. Имя заголовка gh пишет в разном регистре.
const val USER_HEADERS = "HTTP/2.0 200 OK\nX-Oauth-Scopes: gist, project, read:org, repo\n\n{}"
const val COMPACT_HEADERS = "HTTP/2.0 200 OK\nX-OAuth-Scopes:repo,project\n\n{}"
const val NO_SCOPES_HEADERS = "HTTP/2.0 200 OK\n\n{}"

fun makeUserArgs(): List<String> {
    return listOf("api", "user", "--include")
}

fun makeAdminArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}")
}

fun makeTokenEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("gist", "project", "read:org", "repo"), isAdmin = true)
}

fun makeCompactEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = listOf("repo", "project"), isAdmin = true)
}

fun makeNoScopesEnvironment(): EnvironmentFacts {
    return EnvironmentFacts(scopes = emptyList(), isAdmin = false)
}

const val CHECK_COMMIT = "4f2a9c1e"
const val CHECK_RUNS_SUCCESS = "{\"check_runs\": [{\"status\": \"completed\", \"conclusion\": \"success\"}]}"
const val CHECK_RUNS_FAILURE = "{\"check_runs\": [{\"status\": \"completed\", \"conclusion\": \"failure\"}]}"
const val CHECK_RUNS_PENDING = "{\"check_runs\": [{\"status\": \"in_progress\", \"conclusion\": null}]}"
const val CHECK_RUNS_EMPTY = "{\"check_runs\": []}"

fun makeCommitCheckRunsArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/commits/4f2a9c1e/check-runs?check_name=check")
}

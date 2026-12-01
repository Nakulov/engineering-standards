package io.github.nakulov.standards.task.github

import io.github.nakulov.standards.task.cli.TaskError

const val ISSUE = 13
const val PARENT = 14
const val BLOCKER = 8
const val OPEN_BLOCKER = 3
const val CREATED_ISSUE = 40
const val CREATED_PLAIN_ISSUE = 41
const val STATE_JQ = "[.state, ([.labels[].name] | join(\",\"))] | @tsv"
const val BLOCKERS_PATH = "repos/{owner}/{repo}/issues/13/dependencies/blocked_by"
const val BLOCKERS_JQ = ".[] | select(.state == \"open\") | .number"
const val BRANCH = "task/13-x"

fun makeStateArgs(): List<String> {
    return listOf("issue", "view", "13", "--json", "state,labels", "--jq", STATE_JQ)
}

fun makeNodeIdArgs(): List<String> {
    return listOf("issue", "view", "13", "--json", "id", "--jq", ".id")
}

fun makeDatabaseIdArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/issues/13", "--jq", ".id")
}

fun makePullRequestArgs(): List<String> {
    return listOf("pr", "view", "task/13-x", "--json", "number,state", "--jq", "[.number, .state] | @tsv")
}

fun makeOpenTaskInfo(): IssueInfo {
    return IssueInfo(number = ISSUE, open = true, type = "type:task", openBlockers = listOf(OPEN_BLOCKER, BLOCKER))
}

fun makeClosedUntypedInfo(): IssueInfo {
    return IssueInfo(number = ISSUE, open = false, type = null, openBlockers = emptyList())
}

fun makeBlockedBy(): List<Int> {
    return listOf(ISSUE, BLOCKER)
}

fun makeNoPullRequestFailure(): TaskError.Failure {
    return TaskError.Failure(message = "gh: no pull requests found for branch \"task/13-x\"")
}

fun makeBadGatewayFailure(): TaskError.Failure {
    return TaskError.Failure(message = BAD_GATEWAY_MESSAGE)
}

fun makeCreateIssueArgs(): List<String> {
    return listOf(
        "issue",
        "create",
        "--title",
        "Задача",
        "--body",
        "Тело",
        "--label",
        "type:task",
        "--parent",
        "14",
        "--blocked-by",
        "13,8",
    )
}

fun makeCreatePlainIssueArgs(): List<String> {
    return listOf("issue", "create", "--title", "Задача", "--body", "Тело", "--label", "type:bug")
}

fun makeBodyArgs(): List<String> {
    return listOf("issue", "view", "13", "--json", "body", "--jq", ".body")
}

fun makeEditBodyArgs(): List<String> {
    return listOf("issue", "edit", "13", "--body", "Новое тело")
}

package io.github.nakulov.standards.task.github

import io.github.nakulov.standards.task.cli.TaskError

const val ISSUE = 13
const val PARENT = 14
const val BLOCKER = 8
const val OPEN_BLOCKER = 3
const val CREATED_ISSUE = 40
const val CREATED_PLAIN_ISSUE = 41
const val BLOCKERS_PATH = "repos/{owner}/{repo}/issues/13/dependencies/blocked_by"
const val BRANCH = "task/13-x"
const val OPEN_STATE_JSON =
    """{"state":"OPEN","labels":[{"name":"area: a,b","color":"FBCA04","description":null},""" +
        """{"name":"type:task","color":"0E8A16","description":"Тип"}]}"""
const val CLOSED_STATE_JSON = """{"state":"CLOSED","labels":[]}"""
const val BROKEN_STATE_JSON = """{"state":"OPEN"}"""
const val BROKEN_STATE_MESSAGE =
    "gh: ответ не по формату — Field 'labels' is required for type with serial name " +
        "'io.github.nakulov.standards.task.github.IssueStateResponse', but it was missing at path: \$"
const val BLOCKERS_JSON =
    """[[{"number":3,"state":"open"},{"number":5,"state":"closed"}],[{"number":8,"state":"open"}]]"""
const val NO_BLOCKERS_JSON = "[[]]"
const val ISSUE_ID_JSON = """{"id":9013,"number":13}"""
const val NODE_ID_JSON = """{"id":"I_kwDOissue13"}"""
const val TAB_NEWLINE_BODY = "Тело\tс табуляцией\nи строкой"
const val BODY_JSON = """{"body":"\nТело\tс табуляцией\nи строкой\n\n"}"""

const val MERGED_PR_JSON = """{"number":30,"state":"MERGED"}"""
const val OPEN_PR_JSON = """{"number":31,"state":"OPEN"}"""

fun makeStateArgs(): List<String> {
    return listOf(
        "issue",
        "view",
        "13",
        "--json",
        "state,labels",
    )
}

fun makeNodeIdArgs(): List<String> {
    return listOf(
        "issue",
        "view",
        "13",
        "--json",
        "id",
    )
}

fun makeDatabaseIdArgs(): List<String> {
    return listOf("api", "repos/{owner}/{repo}/issues/13")
}

fun makePullRequestArgs(): List<String> {
    return listOf(
        "pr",
        "view",
        "task/13-x",
        "--json",
        "number,state",
    )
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
    return listOf(
        "issue",
        "view",
        "13",
        "--json",
        "body",
    )
}

fun makeEditBodyArgs(): List<String> {
    return listOf("issue", "edit", "13", "--body", "Новое тело")
}

package io.github.nakulov.standards.task.github

import io.github.nakulov.standards.task.shell.ShellResult

const val TITLE = "Скрипты задачи"
const val BAD_GATEWAY_MESSAGE = "gh: HTTP 502: 502 Bad Gateway (https://api.github.com/graphql) — повторите позже"
const val NOT_FOUND_MESSAGE = "gh: GraphQL: Could not resolve to an issue with the number of 13."
const val RETRY_PAUSE = 1000L
const val OPEN_ISSUES_PATH = "repos/owner/repo/issues?state=open"
const val RULESET_BODY = "{\"name\":\"standards/dev\"}"
const val RULESET_RESPONSE = "{\"id\":7}"
const val LABELS_PATH = "repos/owner/repo/labels"
const val RULESETS_PATH = "repos/owner/repo/rulesets"
const val PAGES = "[[{\"id\":1}],[{\"id\":2}]]"

fun makeViewArgs(): List<String> {
    return listOf("issue", "view", "13", "--json", "title")
}

fun makeViewCommand(): List<String> {
    return listOf("gh", "issue", "view", "13", "--json", "title")
}

fun makeEditArgs(): List<String> {
    return listOf("issue", "edit", "13", "--add-label", "type:task")
}

fun makeEditCommand(): List<String> {
    return listOf("gh", "issue", "edit", "13", "--add-label", "type:task")
}

fun makeRulesetCreateArgs(): List<String> {
    return listOf(
        "api",
        "--method",
        "POST",
        "repos/{owner}/{repo}/rulesets",
        "--input",
        "-",
    )
}

fun makeRulesetCreateCommand(): List<String> {
    return listOf(
        "gh",
        "api",
        "--method",
        "POST",
        "repos/{owner}/{repo}/rulesets",
        "--input",
        "-",
    )
}

fun makeRulesetCreateResult(): ShellResult {
    return ShellResult(code = 0, out = "{\"id\":7}\n", err = "")
}

fun makeTitleResult(): ShellResult {
    return ShellResult(code = 0, out = "Скрипты задачи\n", err = "")
}

fun makeBadGateway(): ShellResult {
    return ShellResult(code = 1, out = "", err = "HTTP 502: 502 Bad Gateway (https://api.github.com/graphql)\n")
}

fun makeNotFound(): ShellResult {
    return ShellResult(code = 1, out = "", err = "GraphQL: Could not resolve to an issue with the number of 13.\n")
}

fun makeHttpNotFound(): ShellResult {
    return ShellResult(code = 1, out = "", err = "gh: Not Found (HTTP 404)\n")
}

fun makePlanLimited(): ShellResult {
    return ShellResult(
        code = 1,
        out = "",
        err = "gh: Upgrade to GitHub Pro or make this repository public to enable this feature. (HTTP 403)\n",
    )
}

fun makeLabelsPagesCommand(): List<String> {
    return listOf(
        "gh",
        "api",
        "--paginate",
        "--slurp",
        "repos/owner/repo/labels?per_page=100",
    )
}

fun makeIssuesPagesCommand(): List<String> {
    return listOf(
        "gh",
        "api",
        "--paginate",
        "--slurp",
        "repos/owner/repo/issues?state=open&per_page=100",
    )
}

/** Вывод `--paginate --slurp` по двум страницам — массив страниц, в конце перевод строки. */
fun makePagesResult(): ShellResult {
    return ShellResult(code = 0, out = "[[{\"id\":1}],[{\"id\":2}]]\n", err = "")
}

fun makeRulesetsPagesCommand(): List<String> {
    return listOf(
        "gh",
        "api",
        "--paginate",
        "--slurp",
        "repos/owner/repo/rulesets?per_page=100",
    )
}

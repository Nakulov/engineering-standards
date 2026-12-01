package io.github.nakulov.standards.task.github

const val PULL_URL = "https://github.com/owner/repo/pull/32"
const val PR_LINK_JQ = ".body | split(\"\\n\") | map(sub(\"\\r$\"; \"\")) | " +
    "map(select(test(\"^(Closes|Part of) #[0-9]+$\"))) | .[0] // \"\""

/** `gh pr create` перед ссылкой может напечатать служебные строки. */
const val CREATE_OUTPUT = "Warning: 1 uncommitted change\nhttps://github.com/owner/repo/pull/32"

fun makeCreateDraftArgs(): List<String> {
    return listOf(
        "pr",
        "create",
        "--base",
        "dev",
        "--head",
        "task/13-x",
        "--title",
        "Заголовок",
        "--body",
        "Тело",
        "--draft",
    )
}

fun makeCreateArgs(): List<String> {
    return listOf("pr", "create", "--base", "dev", "--head", "long/13-x", "--title", "Заголовок", "--body", "Тело")
}

fun makePrEditArgs(): List<String> {
    return listOf("pr", "edit", "task/13-x", "--title", "Заголовок", "--body", "Тело")
}

fun makeReadyArgs(): List<String> {
    return listOf("pr", "ready", "task/13-x")
}

fun makeLinkArgs(): List<String> {
    return listOf("pr", "view", "task/13-x", "--json", "body", "--jq", PR_LINK_JQ)
}

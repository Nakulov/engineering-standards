package io.github.nakulov.standards.task.github

const val PULL_URL = "https://github.com/owner/repo/pull/32"
const val LINK_FIRST_JSON = """{"body":"Closes #13\n\nОписание"}"""
const val LINK_AFTER_COMMENT_JSON = """{"body":"<!-- шаблон -->\nPart of #13\nТекст"}"""
const val LINK_CRLF_JSON = """{"body":"Текст\r\nCloses #13\r\n"}"""
const val LINK_LONE_CR_JSON = """{"body":"Closes #13\rТекст"}"""
const val LINK_INLINE_JSON = """{"body":"Смотри Closes #13 здесь"}"""
const val LINK_NONE_JSON = """{"body":"Без связи"}"""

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
    return listOf(
        "pr",
        "view",
        "task/13-x",
        "--json",
        "body",
    )
}
